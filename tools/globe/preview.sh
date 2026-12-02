#!/bin/sh
# Wraps globe.html in the document skeleton the artifact host adds, then serves this folder:
# open http://localhost:8765/preview.html (three.js comes from jsDelivr, so it needs the network). PORT changes the port;
# `preview.sh build` only writes the page, for the "globe" entry in .claude/launch.json to serve.
# preview.html?live takes each new worldmap.json as it lands.
set -e
cd "$(dirname "$0")"
{
  printf '<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Exilecraft Globe</title></head><body style="margin:0">'
  cat globe.html
  printf '</body></html>'
} > preview.html
[ "${1:-}" = build ] && exit 0
exec python3 -m http.server "${PORT:-8765}"
