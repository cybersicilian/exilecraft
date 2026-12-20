#!/usr/bin/env bash
# Installs the pack into pack-run/server (NeoForge dedicated server) and pack-run/client/mods, then boots the server
# once and keeps the log. Needs Java 21, packwiz and network access to Modrinth, CurseForge and maven.neoforged.net.
#
#   PACK_RUN=DIR      install and boot there instead of pack-run (e.g. an APFS clone, `cp -cR pack-run/server DIR/server`,
#                     so a test does not touch the shared install)
#   BOOT_NO_INSTALL=1 reuse the pinned dependencies already in PACK_RUN (no packwiz, no network)
#   BOOT_OURS=0       leave out our own mods
#   BOOT_ALLOW_PARTIAL=1  diagnostic boot with only the available pack JARs
#   BOOT_SKIP="name1 name2" temporarily omit matching JARs in the test instances
#   BOOT_CLIENT=1     after the server boot, boot the client too (pack/tools/boot-client.sh; needs BOOT_CLIENT_CMD)
#   BOOT_TIMEOUT=SEC  give up on reaching Done after SEC seconds (default 900; a loaded machine needs longer)
#   BOOT_TIMING=0|1   the wall-clock budget tests first (:exile-wilderness:timingTest, #3034): default runs them only
#                     on a quiet machine (1-minute load under half the cores) and says so when it skips; 1 always, 0 never
set -euo pipefail
export PATH="$PATH:$HOME/go/bin"  # packwiz installs here via go install
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
PACK="$ROOT/pack"
RUN="${PACK_RUN:-$ROOT/pack-run}"
NEOFORGE="$(sed -n 's/^neoforge = "\(.*\)"/\1/p' "$PACK/pack.toml")"
mkdir -p "$RUN/server" "$RUN/client"
RUN="$(cd "$RUN" && pwd)"
BOOT="$RUN/packwiz-installer-bootstrap.jar"
# The wall-clock budgets (@Tag("timing"), outside `build` since #2954) run here, before the install and the boot load
# the machine: on a busy Mac they fail on load, not on a regression, so by default they wait for a quiet one.
TIMING="${BOOT_TIMING:-auto}"
if [ "$TIMING" = auto ]; then
  CORES="$(sysctl -n hw.ncpu 2>/dev/null || nproc 2>/dev/null || echo 1)"
  LOAD="$(uptime | sed -n 's/.*load averages*: *\([0-9.]*\).*/\1/p')"
  if awk -v l="${LOAD:-}" -v c="$CORES" 'BEGIN { exit !(l != "" && l + 0 < c / 2) }'; then TIMING=1
  else TIMING=0; echo "Timing tests skipped: load ${LOAD:-unknown} on $CORES cores (BOOT_TIMING=1 runs them anyway)"; fi
fi
if [ "$TIMING" = 1 ]; then
  (cd "$ROOT" && python3 tools/game-slot/build.py :exile-wilderness:timingTest) \
    || { echo "Timing tests failed: :exile-wilderness:timingTest (#3034); BOOT_TIMING=0 boots without them" >&2; exit 1; }
fi
if [ "${BOOT_NO_INSTALL:-0}" != 1 ]; then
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
fi

# Restore diagnostic skips before synchronizing the tracked JARs.
cd "$RUN/server"
mkdir -p mods mods-skipped
for jar in mods-skipped/*.jar; do
  if [ -f "$jar" ]; then
    # A fresh packwiz install can already have replaced a skipped dependency.
    if [ -e "mods/${jar##*/}" ]; then rm "$jar"; else mv "$jar" mods/; fi
  fi
done
# Boot on a spare port (BOOT_PORT, default 25599) so a dev server already on 25565 does not block the bind.
PORT="${BOOT_PORT:-25599}"
touch server.properties
if grep -q '^server-port=' server.properties; then sed -i.bak "s/^server-port=.*/server-port=$PORT/" server.properties; rm -f server.properties.bak
else echo "server-port=$PORT" >> server.properties; fi
# Boot inside the pack's memory budget (docs/memory-budget.md): BOOT_XMX, default 8G. Without a cap the JVM takes a
# quarter of the machine (32 GB on a 128 GB Mac), which hides a pack that no longer fits. GC log in logs/gc.log.
# The JVM opens that file before NeoForge makes logs/, so a fresh install would fail with "Could not create the JVM".
mkdir -p logs
printf -- '-Xmx%s\n-XX:ReservedCodeCacheSize=512m\n-XX:+UseStringDeduplication\n-XX:SoftRefLRUPolicyMSPerMB=100\n-Xlog:gc*:file=logs/gc.log:time,uptime\n' "${BOOT_XMX:-8G}" > user_jvm_args.txt
# Our data packs (datapacks/*/pack.mcmeta) go into the world the server loads, mirrored from the repo on every boot.
# A copy left from an earlier run goes stale (#308: an old exile-progression without its mod_loaded conditions kept
# Create Aeronautics' engine recipe after the mod was set aside, and Create's parser threw at datapack load).
LEVEL="$(sed -n 's/^level-name=//p' server.properties)"; LEVEL="${LEVEL:-world}"
python3 "$ROOT/pack/tools/pack-artifacts.py" stage mods --track --profile boot --datapacks "$LEVEL/datapacks"
for skip in ${BOOT_SKIP:-}; do
  case "$skip" in *[!a-zA-Z0-9_.+-]*) echo "Invalid BOOT_SKIP prefix: $skip" >&2; exit 1 ;; esac
  for jar in mods/"$skip"*.jar; do
    if [ -f "$jar" ]; then mv "$jar" mods-skipped/; echo "Skipping $jar for this boot"; fi
  done
done
# One modded Minecraft per machine (tools/game-slot): wait for the slot before booting.
"$ROOT/tools/game-slot/game-slot.sh" boot-test || exit 1
python3 "$ROOT/pack/tools/boot-check.py" server "$PWD" \
  --probe-ready --timeout "${BOOT_TIMEOUT:-900}" --hold "${BOOT_HOLD:-0}"
[ "${BOOT_CLIENT:-0}" != 1 ] || exec "$ROOT/pack/tools/boot-client.sh"
