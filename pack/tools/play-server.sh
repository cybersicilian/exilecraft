#!/usr/bin/env bash
# The playtest server: the checkout's pack on this Mac, left running for people to join (not a boot test).
#
#   pack/tools/play-server.sh            sync pack, our built jars and data packs into pack-run/playtest/server; start it
#   pack/tools/play-server.sh stop       stop it (saves the world; killed after PLAY_STOP_WAIT s if the stop hangs, #3553)
#   pack/tools/play-server.sh cmd TEXT   run a console command, e.g. cmd op SomeName
#
#   PLAY_PORT   port (default 25565)     PLAY_WORLD  world folder (default playtest)
#   PLAY_OP     player to op, name:uuid  PLAY_XMX    heap (default 8G, the pack's cap)
#
# Build first (python3 pack/tools/pack-artifacts.py build). The server never opens e4mc's public tunnel. The
# diegetics test kit (tools/diegetics) goes into this world only. Clients must run the same pack: install-instance.sh.
set -euo pipefail
export PATH="$PATH:$HOME/go/bin"  # packwiz
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
RUN="$ROOT/pack-run/playtest"; SERVER="$RUN/server"; PORT="${PLAY_PORT:-25565}"; LEVEL="${PLAY_WORLD:-playtest}"
BOOT="$ROOT/pack-run/packwiz-installer-bootstrap.jar"

pid() { pgrep -f "unix_args.txt nogui" | while read -r p; do
  if lsof -a -p "$p" -d cwd -Fn 2>/dev/null | grep -qx "n$SERVER"; then echo "$p"; fi; done; }

case "${1:-start}" in
  stop) [ -n "$(pid)" ] || { echo "not running"; exit 0; }
        # Watchdog (#3553): a stop can livelock in ChunkMap.processUnloads after saving, and the orphaned JVM then holds
        # the machine's game slot. After PLAY_STOP_WAIT seconds (default 120) dump its threads into logs/, then
        # SIGTERM and, 15 s later, SIGKILL the server's own JVM (pid() matches this server's folder only).
        echo stop > "$SERVER/console.fifo"; waited=0
        while [ -n "$(pid)" ] && [ "$waited" -lt "${PLAY_STOP_WAIT:-120}" ]; do sleep 1; waited=$((waited + 1)); done
        if [ -n "$(pid)" ]; then
          p="$(pid | head -1)"; dump="$SERVER/logs/stop-hang-$(date +%Y%m%d-%H%M%S).jstack"
          echo "stop hung for ${waited}s (#3553): thread dump to $dump, then SIGTERM/SIGKILL $p" >&2
          jstack "$p" > "$dump" 2>&1 || true
          kill -TERM "$p" 2>/dev/null || true; sleep 15
          [ -z "$(pid)" ] || kill -KILL "$p" 2>/dev/null || true
          sleep 1
        fi
        [ -z "$(pid)" ] && echo "stopped" || { echo "still running" >&2; exit 1; }; exit 0 ;;
  cmd)  shift; [ -n "$(pid)" ] || { echo "not running" >&2; exit 1; }
        echo "$*" > "$SERVER/console.fifo"; sleep 2; tail -5 "$SERVER/server.log"; exit 0 ;;
  start) ;;
  *) sed -n '2,14p' "$0"; exit 1 ;;
esac
[ -z "$(pid)" ] || { echo "already running (pid $(pid)); play-server.sh stop first" >&2; exit 2; }
lsof -nP -iTCP:"$PORT" -sTCP:LISTEN >/dev/null 2>&1 && { echo "port $PORT is taken" >&2; exit 2; }
[ -f "$SERVER/run.sh" ] || { echo "no NeoForge server in $SERVER (clone one: cp -cR pack-run/server $SERVER)" >&2; exit 1; }

cd "$SERVER"
java -jar "$BOOT" -g -s server "file://$ROOT/pack/pack.toml" > "$RUN/install.log" 2>&1 || { tail -20 "$RUN/install.log"; exit 1; }

python3 "$ROOT/pack/tools/pack-artifacts.py" stage mods --track --datapacks "$LEVEL/datapacks"
mkdir -p "$LEVEL/datapacks" logs config/e4mc
rsync -a --delete "$ROOT/tools/diegetics/pack/" "$LEVEL/datapacks/diegetics/"

set_key() { # file key value
  touch "$1"; grep -v "^$2 *=" "$1" > "$1.new" || true; printf '%s=%s\n' "$2" "$3" >> "$1.new"; mv "$1.new" "$1"; }
set_key server.properties server-port "$PORT"
set_key server.properties level-name "$LEVEL"
set_key server.properties allow-flight true        # gliders, jetpacks and contraptions
set_key server.properties max-tick-time -1         # a busy Mac must not trip the watchdog
set_key server.properties region-file-compression lz4  # chunks load and save faster than deflate (larger files)
set_key server.properties motd "Exilecraft playtest $(git -C "$ROOT" rev-parse --short HEAD)\nHear ticking? Take notes."
set_key config/e4mc/e4mc.toml hostEnabled false
set_key config/e4mc/e4mc.toml dialtoneHostEnabled false
if [ -n "${PLAY_OP:-}" ]; then
  printf '[{"uuid":"%s","name":"%s","level":4,"bypassesPlayerLimit":false}]\n' "${PLAY_OP#*:}" "${PLAY_OP%%:*}" > ops.json
fi
printf -- '-Xmx%s\n-XX:ReservedCodeCacheSize=512m\n-XX:+UseStringDeduplication\n-XX:SoftRefLRUPolicyMSPerMB=100\n-Xlog:gc*:file=logs/gc.log:time,uptime\n' "${PLAY_XMX:-8G}" > user_jvm_args.txt

"$ROOT/tools/game-slot/game-slot.sh" play-server || exit 1
rm -f console.fifo; mkfifo -m 600 console.fifo
exec 3<>console.fifo
nohup ./run.sh nogui <&3 > server.log 2>&1 &
disown
echo "starting; log: $SERVER/server.log"
