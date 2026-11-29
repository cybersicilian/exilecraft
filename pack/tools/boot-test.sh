#!/usr/bin/env bash
# Installs the pack into pack-run/server (NeoForge dedicated server) and pack-run/client/mods, then boots the server
# once and keeps the log. Needs Java 21, packwiz and network access to Modrinth, CurseForge and maven.neoforged.net.
set -euo pipefail
export PATH="$PATH:$HOME/go/bin"  # packwiz installs here via go install
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
PACK="$ROOT/pack"
RUN="$ROOT/pack-run"
NEOFORGE="$(sed -n 's/^neoforge = "\(.*\)"/\1/p' "$PACK/pack.toml")"
BOOT="$RUN/packwiz-installer-bootstrap.jar"
mkdir -p "$RUN/server" "$RUN/client"
(cd "$PACK" && packwiz refresh)
[ -f "$BOOT" ] || curl -fL -o "$BOOT" https://github.com/packwiz/packwiz-installer-bootstrap/releases/latest/download/packwiz-installer-bootstrap.jar

# NeoForge server
cd "$RUN/server"
if [ ! -f run.sh ]; then
  curl -fL -o neoforge-installer.jar "https://maven.neoforged.net/releases/net/neoforged/neoforge/$NEOFORGE/neoforge-$NEOFORGE-installer.jar"
  java -jar neoforge-installer.jar --install-server .
fi
echo "eula=true" > eula.txt
java -jar "$BOOT" -g -s server "file://$PACK/pack.toml"

# Client mods folder (for the Prism instance, #3)
(cd "$RUN/client" && java -jar "$BOOT" -g -s client "file://$PACK/pack.toml")

# Boot once: stop as soon as the server reports Done, or give up after 15 minutes.
# BOOT_SKIP="name1 name2" moves mods/<name>*.jar aside for this run only (to look past a known conflict); the
# manifest is untouched and the next install puts them back.
cd "$RUN/server"
mkdir -p mods-skipped
mv mods-skipped/*.jar mods/ 2>/dev/null || true
for skip in ${BOOT_SKIP:-}; do mv mods/"$skip"*.jar mods-skipped/ 2>/dev/null && echo "Skipping $skip for this boot"; done
# Boot on a spare port (BOOT_PORT, default 25599) so a dev server already on 25565 does not block the bind.
PORT="${BOOT_PORT:-25599}"
touch server.properties
if grep -q '^server-port=' server.properties; then sed -i.bak "s/^server-port=.*/server-port=$PORT/" server.properties; rm -f server.properties.bak
else echo "server-port=$PORT" >> server.properties; fi
rm -f boot.log
mkfifo -m 600 console.fifo 2>/dev/null || true
( sleep 900; echo stop ) > console.fifo &
TIMER=$!
./run.sh nogui < console.fifo 2>&1 | tee boot.log | while IFS= read -r line; do
  case "$line" in
    # BOOT_HOLD=<seconds> keeps the server ticking that long after Done (lazily loaded classes, such as entity
    # tracking, only apply their mixins once the world runs).
    *"Done ("*) kill "$TIMER" 2>/dev/null; ( sleep "${BOOT_HOLD:-0}"; echo stop > console.fifo ) & ;;
    # A crashed server can hang on non-daemon threads; kill this server's JVM (matched by working directory).
    *"This crash report has been saved to"*)
      ( sleep 20; for pid in $(pgrep -f "unix_args.txt nogui"); do
          lsof -a -p "$pid" -d cwd -Fn 2>/dev/null | grep -qx "n$RUN/server" || continue
          # A hung JVM can ignore SIGTERM (run 10 did, and held the world's session.lock for the next run).
          kill "$pid"; sleep 15; kill -9 "$pid" 2>/dev/null || true; done ) & ;;
  esac
done || echo "Server exited with an error"
kill "$TIMER" 2>/dev/null || true
rm -f console.fifo
grep -E "Done \(|ERROR|Exception|Mixin apply failed|Missing or unsupported mandatory dependencies" boot.log | head -200 > boot-summary.txt || true
echo "Log: $RUN/server/boot.log  Summary: $RUN/server/boot-summary.txt"
