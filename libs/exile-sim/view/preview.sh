#!/bin/sh
# Serves the page with the recorded histories beside it: open http://localhost:8774/view/
set -e
cd "$(dirname "$0")/.."
exec python3 -m http.server "${PORT:-8774}" --bind 127.0.0.1
