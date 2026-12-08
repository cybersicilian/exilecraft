#!/usr/bin/env bash
# Drafts remodels with ChatGPT through Codex (docs/creatures.md), a few at a time:
#   tools/textures/creature_drafts/draft.sh butterfly clam ...
# Each NAME_prompt.txt (written by briefs.py) draws NAME_raw.png and carries on with NAME_model_prompt.txt. A NAME whose
# NAME.variants.json exists is kept (delete it to redraft). Run with the command sandbox off: inside it Codex can't
# reach chatgpt.com. CODEX_MODEL picks the model (gpt-6.1-sol is offered on the account; 2026-12-03).
set -u
cd "$(dirname "$0")"
model="${CODEX_MODEL:-gpt-6.1-sol}"
at_once="${DRAFTS_AT_ONCE:-3}"
logs="${TMPDIR:-/tmp}/creature_drafts"
mkdir -p "$logs"
running=0
for name in "$@"; do
  [ -f "$name.variants.json" ] && { echo "$name: kept"; continue; }
  (codex exec -m "$model" -c service_tier=default -s workspace-write "$(cat "${name}_prompt.txt")" \
     </dev/null >"$logs/$name.log" 2>&1
   if [ -f "$name.variants.json" ]; then echo "$name: drafted"; else echo "$name: failed, see $logs/$name.log"; fi) &
  running=$((running + 1))
  if [ "$running" -ge "$at_once" ]; then wait; running=0; fi
done
wait
