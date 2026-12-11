#!/usr/bin/env bash
# Drafts item sheets with ChatGPT image generation through Codex (docs/sprite-style.md), a few at a time:
#   tools/textures/item_drafts/draft.sh sweep_a sweep_b ...
# Each NAME_prompt.txt beside this file becomes NAME_raw.png, drawn with the style guide sheet attached; an existing
# NAME_raw.png is kept (delete it to redraw). A redraw sheet also attaches its NAME_current.png, the icons as they are. Run with the command sandbox off: inside it Codex can't reach chatgpt.com.
# CODEX_MODEL picks the model (gpt-6.1-sol is offered on the account, 2026-12-03); DRAFTS_AT_ONCE how many run together.
set -u
cd "$(dirname "$0")"
model="${CODEX_MODEL:-gpt-6.1-sol}"
at_once="${DRAFTS_AT_ONCE:-4}"
style="$(cd ../../.. && pwd)/docs/art/sprite-style-draft.png"
logs="${TMPDIR:-/tmp}/item_drafts"
mkdir -p "$logs"
running=0
for name in "$@"; do
  [ -f "${name}_raw.png" ] && { echo "$name: kept"; continue; }
  images=(-i "$style"); [ -f "${name}_current.png" ] && images+=(-i "${name}_current.png")
  (codex exec -m "$model" -c service_tier=default -s workspace-write "${images[@]}" -- \
     "Use your built-in image generation tool (image_gen) once to make ONE square 1024x1024 PNG, then copy the generated file to ./${name}_raw.png in the current directory and stop. Do not write code to draw it. The first attached image is the style guide: follow its drawing style.

$(cat "${name}_prompt.txt")" </dev/null >"$logs/$name.log" 2>&1
   if [ -f "${name}_raw.png" ]; then echo "$name: drawn"; else echo "$name: failed, see $logs/$name.log"; fi) &
  running=$((running + 1))
  if [ "$running" -ge "$at_once" ]; then wait; running=0; fi   # macOS bash 3.2 has no wait -n: whole batches
done
wait
