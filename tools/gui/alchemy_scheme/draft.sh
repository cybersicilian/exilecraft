#!/usr/bin/env bash
# Drafts the scheme's sheets with ChatGPT image generation through Codex (docs/sprite-style.md), a few at a time.
#   tools/gui/alchemy_scheme/draft.sh effects_02 effects_03 ...
# Each NAME_prompt.txt beside this file becomes NAME.png; an existing NAME.png is kept (delete it to redraw).
# CODEX_MODEL picks a model the ChatGPT account offers (2026-12-03: gpt-6.2-sol is not offered, gpt-6.1-sol is).
set -u
cd "$(dirname "$0")"
model="${CODEX_MODEL:-gpt-6.1-sol}"
at_once="${DRAFTS_AT_ONCE:-3}"
logs="${TMPDIR:-/tmp}/alchemy_scheme_drafts"
mkdir -p "$logs"
running=0
for name in "$@"; do
  [ -f "$name.png" ] && { echo "$name: kept"; continue; }
  (codex exec -m "$model" -c service_tier=default -s workspace-write "$(cat "${name}_prompt.txt")" \
     </dev/null >"$logs/$name.log" 2>&1
   if [ -f "$name.png" ]; then echo "$name: drawn"; else echo "$name: failed, see $logs/$name.log"; fi) &
  running=$((running + 1))
  if [ "$running" -ge "$at_once" ]; then wait; running=0; fi   # macOS bash 3.2 has no wait -n: whole batches
done
wait
