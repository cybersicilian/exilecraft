#!/bin/sh
# Serves a built atlas folder (default: the seed 2027 one) at http://localhost:${PORT:-8790}/
exec node "$(dirname "$0")/serve.mjs" "$@"
