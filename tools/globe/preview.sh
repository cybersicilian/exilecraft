#!/bin/sh
# Wraps globe.html in the document skeleton the artifact host adds, then serves this folder:
# open http://localhost:8765/preview.html (three.js comes from jsDelivr, so it needs the network).
set -e
cd "$(dirname "$0")"
{
  printf '<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Exilecraft Globe</title></head><body style="margin:0">'
  cat globe.html
  printf '</body></html>'
} > preview.html
exec python3 -m http.server 8765
