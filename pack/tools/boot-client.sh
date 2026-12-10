#!/usr/bin/env bash
# Client boot test (#179): builds a separate instance pack-run/client-test (never the first-look instance) from
# pack-run/client/mods plus pack-run/for-instance/, launches the client through BOOT_CLIENT_CMD, waits for the title
# screen in the log (or a crash report), then quits it. Called by boot-test.sh when BOOT_CLIENT=1.
#
#   BOOT_CLIENT_CMD   command that launches the client with its game dir in $CLIENT_DIR and writes logs/latest.log
#                     there (e.g. a Prism CLI line or a direct NeoForge client launch); required, no default
#   BOOT_CLIENT_TIMEOUT  seconds to wait for the title screen (default 900)
#   PACK_RUN          as in boot-test.sh
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
RUN="${PACK_RUN:-$ROOT/pack-run}"
CLIENT_DIR="$RUN/client-test"
: "${BOOT_CLIENT_CMD:?set BOOT_CLIENT_CMD to the command that launches the client in \$CLIENT_DIR}"
[ -d "$RUN/client/mods" ] || { echo "no $RUN/client/mods: run boot-test.sh once without BOOT_NO_INSTALL" >&2; exit 1; }
mkdir -p "$CLIENT_DIR/logs"
rsync -a --delete "$RUN/client/mods/" "$CLIENT_DIR/mods/"
[ -d "$RUN/for-instance" ] && rsync -a "$RUN/for-instance/" "$CLIENT_DIR/mods-extra/" \
  && for f in "$CLIENT_DIR"/mods-extra/*.jar; do [ -f "$f" ] && mv "$f" "$CLIENT_DIR/mods/"; done
[ -d "$CLIENT_DIR/mods-extra/config" ] && rsync -a "$CLIENT_DIR/mods-extra/config/" "$CLIENT_DIR/config/"
rm -rf "$CLIENT_DIR/mods-extra" "$CLIENT_DIR/logs/latest.log"
"$ROOT/tools/game-slot/game-slot.sh" boot-client || exit 1
export CLIENT_DIR
bash -c "$BOOT_CLIENT_CMD" > "$CLIENT_DIR/launch.log" 2>&1 &
PID=$!
STATUS=timeout
for ((i = 0; i < ${BOOT_CLIENT_TIMEOUT:-900}; i += 3)); do
  LOG="$CLIENT_DIR/logs/latest.log"
  if ls "$CLIENT_DIR"/crash-reports/crash-* >/dev/null 2>&1; then STATUS=crash; break; fi
  # Title screen: the client reports it once the loading overlay is gone (NeoForge logs "Created: ... textures" and
  # the first Screen is TitleScreen); match the sound engine start that follows it.
  if [ -f "$LOG" ] && grep -qE "Sound engine started|OpenAL initialized" "$LOG"; then STATUS=title; break; fi
  kill -0 "$PID" 2>/dev/null || { STATUS=exited; break; }
  sleep 3
done
# Quit: the client has no console, so stop its JVM (matched by game directory).
for p in $(pgrep -f "$CLIENT_DIR" || true); do kill "$p" 2>/dev/null || true; done
sleep 10; for p in $(pgrep -f "$CLIENT_DIR" || true); do kill -9 "$p" 2>/dev/null || true; done
grep -E "ERROR|Exception|Mixin apply failed|Mixin transformation|Missing or unsupported mandatory" "$CLIENT_DIR/logs/latest.log" 2>/dev/null \
  | head -200 > "$CLIENT_DIR/boot-summary.txt" || true
echo "Client: $STATUS  Log: $CLIENT_DIR/logs/latest.log  Summary: $CLIENT_DIR/boot-summary.txt"
[ "$STATUS" = title ]
