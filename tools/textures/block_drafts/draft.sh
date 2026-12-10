#!/usr/bin/env bash
# Drafts sheets of block faces with ChatGPT image generation through Codex (tools/textures/README.md), a few at a time:
#   tools/textures/block_drafts/draft.sh blocks_01 ...
# Each NAME_prompt.txt beside this file becomes NAME.png; an existing NAME.png is kept (delete it to redraw). Run with
# the command sandbox off. block_faces.py fits them. CODEX_MODEL picks the model; DRAFTS_AT_ONCE how many run together.
set -u
cd "$(dirname "$0")"
model="${CODEX_MODEL:-gpt-6.1-sol}"
at_once="${DRAFTS_AT_ONCE:-4}"
logs="${TMPDIR:-/tmp}/block_drafts"
mkdir -p "$logs"
running=0
for name in "$@"; do
  [ -f "$name.png" ] && { echo "$name: kept"; continue; }
  (codex exec -m "$model" -c service_tier=default -s workspace-write -- \
     "Use your built-in image generation tool (image_gen) once to make ONE square 1024x1024 PNG, then copy the generated file to ./$name.png in the current directory and stop. Do not write code to draw it.

$(cat "${name}_prompt.txt")" </dev/null >"$logs/$name.log" 2>&1
   if [ -f "$name.png" ]; then echo "$name: drawn"; else echo "$name: failed, see $logs/$name.log"; fi) &
  running=$((running + 1))
  if [ "$running" -ge "$at_once" ]; then wait; running=0; fi
done
wait
