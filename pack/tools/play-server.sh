#!/usr/bin/env bash
# The playtest server: the checkout's pack on this Mac, left running for people to join (not a boot test).
#
#   pack/tools/play-server.sh            sync pack, our built jars and data packs into pack-run/playtest/server; start it
#   pack/tools/play-server.sh stop       stop it (saves the world)
#   pack/tools/play-server.sh cmd TEXT   run a console command, e.g. cmd op SomeName
#
#   PLAY_PORT   port (default 25565)     PLAY_WORLD  world folder (default playtest)
#   PLAY_OP     player to op, name:uuid  PLAY_XMX    heap (default 8G, the pack's cap)
#
# Build first (./gradlew buildMods): it takes the jars in mods/*/dist. The server never opens e4mc's public tunnel. The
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
        echo stop > "$SERVER/console.fifo"; while [ -n "$(pid)" ]; do sleep 1; done; echo "stopped"; exit 0 ;;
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

# Our jars, as boot-test.sh copies them; mods/.exile-ours lists the last copy so stale ones go first.
OURS=mods/.exile-ours
if [ -f "$OURS" ]; then while IFS= read -r f; do rm -f "mods/$f"; done < "$OURS"; fi
: > "$OURS"
for jar in "$ROOT"/mods/*/dist/*.jar "$ROOT"/mods/tide/versions/1.21.1-neoforge/build/libs/tide-neoforge-1.21.1-*.jar; do
  [ -f "$jar" ] || continue
  case "$(basename "$jar")" in exile_lens*|*-sources.jar) continue ;; esac
  [ "$(wc -c < "$jar")" -gt 1000 ] || continue   # an empty Stonecutter build of Tide
  cp "$jar" mods/ && basename "$jar" >> "$OURS"
done

mkdir -p "$LEVEL/datapacks" logs config/e4mc
for dp in "$ROOT"/datapacks/*/pack.mcmeta; do
  rsync -a --delete "$(dirname "$dp")/" "$LEVEL/datapacks/$(basename "$(dirname "$dp")")/"
done
rsync -a --delete "$ROOT/tools/diegetics/pack/" "$LEVEL/datapacks/diegetics/"

set_key() { # file key value
  touch "$1"; grep -v "^$2 *=" "$1" > "$1.new" || true; echo "$2=$3" >> "$1.new"; mv "$1.new" "$1"; }
set_key server.properties server-port "$PORT"
set_key server.properties level-name "$LEVEL"
set_key server.properties allow-flight true        # gliders, jetpacks and contraptions
set_key server.properties max-tick-time -1         # a busy Mac must not trip the watchdog
set_key server.properties region-file-compression lz4  # chunks load and save faster than deflate (larger files)
set_key server.properties motd "Exilecraft playtest $(git -C "$ROOT" rev-parse --short HEAD)"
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
