#!/bin/sh
# Serves the page with the recorded histories beside it: open http://localhost:8774/view/
# EXILE_WORLD=<a world's save folder> also shows that world's economy at http://localhost:8774/view/economy.html
set -e
cd "$(dirname "$0")/.."
if [ -n "$EXILE_WORLD" ]; then
  ln -sfn "$EXILE_WORLD/exile" view/.world
fi
exec python3 -m http.server "${PORT:-8774}" --bind 127.0.0.1
