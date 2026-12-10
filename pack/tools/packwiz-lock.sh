#!/usr/bin/env bash
# pack/tools/packwiz-lock.sh CMD [ARGS...]: run CMD while holding the machine's one packwiz lock (#3156).
#
# packwiz writes its download cache index (~/Library/Caches/packwiz/cache/index.json) without a lock, and two runs at
# once (export.sh, install-instance.sh, a `packwiz refresh` from another session) left it with columns of different
# lengths, so `packwiz modrinth export` panicked. Every pack script runs its packwiz calls through this, so one runs at
# a time across checkouts and sessions; the rest wait in turn. Before CMD runs, a damaged index is rebuilt from the
# cached files (pack/tools/packwiz_cache.py repair), so nothing is downloaded again.
#
#   EXILE_PACKWIZ_WAIT   seconds to wait for the lock before giving up (default 1800)
# A lock whose holder has exited is taken over at once. mkdir is the lock: atomic, and on every macOS without flock.
set -euo pipefail
[ $# -gt 0 ] || { echo "usage: $0 CMD [ARGS...]" >&2; exit 2; }
here="$(cd "$(dirname "$0")" && pwd)"
lock="${XDG_CACHE_HOME:-$HOME/.cache}/exile-packwiz.lock"
mkdir -p "$(dirname "$lock")"
wait_s="${EXILE_PACKWIZ_WAIT:-1800}"
start=$(date +%s); said=""
until mkdir "$lock" 2>/dev/null; do
  holder="$(cat "$lock/pid" 2>/dev/null || true)"
  if [ -n "$holder" ] && ! kill -0 "$holder" 2>/dev/null; then
    rm -rf "$lock"; continue  # its holder is gone
  fi
  if [ -z "$said" ]; then echo "packwiz-lock: waiting for pid ${holder:-?} ($(cat "$lock/what" 2>/dev/null || echo packwiz))" >&2; said=1; fi
  if [ $(( $(date +%s) - start )) -ge "$wait_s" ]; then echo "packwiz-lock: gave up after ${wait_s}s" >&2; exit 1; fi
  sleep 2
done
echo $$ > "$lock/pid"; echo "$*" > "$lock/what"
trap 'rm -rf "$lock"' EXIT INT TERM
python3 "$here/packwiz_cache.py" repair >&2
"$@"
