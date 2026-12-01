#!/usr/bin/env bash
# Installs the pack into pack-run/server (NeoForge dedicated server) and pack-run/client/mods, then boots the server
# once and keeps the log. Needs Java 21, packwiz and network access to Modrinth, CurseForge and maven.neoforged.net.
#
#   PACK_RUN=DIR      install and boot there instead of pack-run (e.g. an APFS clone, `cp -cR pack-run/server DIR/server`,
#                     so a test does not touch the shared install)
#   BOOT_NO_INSTALL=1 boot the mods already installed in PACK_RUN (no packwiz, no network)
#   BOOT_OURS=0       leave out our own mods (default: in, see below)
set -euo pipefail
export PATH="$PATH:$HOME/go/bin"  # packwiz installs here via go install
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
PACK="$ROOT/pack"
RUN="${PACK_RUN:-$ROOT/pack-run}"
NEOFORGE="$(sed -n 's/^neoforge = "\(.*\)"/\1/p' "$PACK/pack.toml")"
BOOT="$RUN/packwiz-installer-bootstrap.jar"
mkdir -p "$RUN/server" "$RUN/client"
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

# Our own mods, as pack/tools/export.sh ships them (#606): every mods/*/dist/*.jar from `./gradlew buildMods` except
# Exile Lens (dev only), and the Tide fork when built. Without them the data pack's recipe rules (Exile Core) never run,
# so ten thousand removed recipes come back. mods/.exile-ours lists what was copied, so the next run removes stale
# copies first; packwiz leaves jars it did not install alone.
cd "$RUN/server"
OURS=mods/.exile-ours
[ -f "$OURS" ] && while IFS= read -r f; do rm -f "mods/$f"; done < "$OURS"
: > "$OURS"
if [ "${BOOT_OURS:-1}" = 1 ]; then
  for jar in "$ROOT"/mods/*/dist/*.jar "$ROOT"/mods/tide/versions/1.21.1-neoforge/build/libs/tide-neoforge-1.21.1-*.jar; do
    [ -f "$jar" ] || continue
    case "$(basename "$jar")" in exile_lens*|*-sources.jar) continue ;; esac
    [ "$(wc -c < "$jar")" -gt 1000 ] || continue   # an empty Stonecutter build of Tide
    cp "$jar" mods/ && basename "$jar" >> "$OURS"
  done
  if [ -s "$OURS" ]; then echo "Our mods: $(tr '\n' ' ' < "$OURS")"
  else echo "warning: no built jars in mods/*/dist (run ./gradlew buildMods): booting without our mods, so recipe rules don't apply" >&2; fi
fi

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
# Simple Voice Chat's UDP port too (BOOT_VOICE_PORT, default 24599): when another server holds 24454 the bind fails
# and this JVM exits seconds after Done with no crash report, so BOOT_HOLD never held (found 29 Nov 2026).
VOICE=config/voicechat/voicechat-server.properties
[ -f "$VOICE" ] && sed -i.bak "s/^port=.*/port=${BOOT_VOICE_PORT:-24599}/" "$VOICE" && rm -f "$VOICE.bak"
# Boot inside the pack's memory budget (docs/memory-budget.md): BOOT_XMX, default 8G. Without a cap the JVM takes a
# quarter of the machine (32 GB on a 128 GB Mac), which hides a pack that no longer fits. GC log in logs/gc.log.
# The JVM opens that file before NeoForge makes logs/, so a fresh install would fail with "Could not create the JVM".
mkdir -p logs
printf -- '-Xms%s\n-Xmx%s\n-XX:+UseG1GC\n-XX:MaxGCPauseMillis=50\n-XX:G1ReservePercent=15\n-XX:+AlwaysPreTouch\n-XX:+ExplicitGCInvokesConcurrent\n-XX:MetaspaceSize=1G\n-XX:ReservedCodeCacheSize=512m\n-XX:+UseStringDeduplication\n-XX:SoftRefLRUPolicyMSPerMB=100\n-Xlog:gc*:file=logs/gc.log:time,uptime\n' "${BOOT_XMX:-8G}" "${BOOT_XMX:-8G}" > user_jvm_args.txt
# Our data packs (datapacks/*/pack.mcmeta) go into the world the server loads, mirrored from the repo on every boot.
# A copy left from an earlier run goes stale (#308: an old exile-progression without its mod_loaded conditions kept
# Create Aeronautics' engine recipe after the mod was set aside, and Create's parser threw at datapack load).
LEVEL="$(sed -n 's/^level-name=//p' server.properties)"; LEVEL="${LEVEL:-world}"
mkdir -p "$LEVEL/datapacks"
for dp in "$ROOT"/datapacks/*/pack.mcmeta; do
  name="$(basename "$(dirname "$dp")")"
  rsync -a --delete "$(dirname "$dp")/" "$LEVEL/datapacks/$name/" && echo "Data pack $name -> $LEVEL/datapacks"
done
# One modded Minecraft per machine (tools/game-slot): wait for the slot before booting.
"$ROOT/tools/game-slot/game-slot.sh" boot-test || exit 1
rm -f boot.log
mkfifo -m 600 console.fifo 2>/dev/null || true
# Hold the console open for the whole run so no writer closing it ends the server's input; every stop goes through fd 3.
exec 3<>console.fifo
( sleep 900; echo stop >&3 ) &
TIMER=$!
./run.sh nogui < console.fifo 2>&1 | tee boot.log | while IFS= read -r line; do
  case "$line" in
    # BOOT_HOLD=<seconds> keeps the server ticking that long after Done (lazily loaded classes, such as entity
    # tracking, only apply their mixins once the world runs).
    *"Done ("*) kill "$TIMER" 2>/dev/null; ( sleep "${BOOT_HOLD:-0}"; echo stop >&3 ) & ;;
    # A crashed server can hang on non-daemon threads; kill this server's JVM (matched by working directory).
    *"This crash report has been saved to"*)
      ( sleep 20; for pid in $(pgrep -f "unix_args.txt nogui"); do
          lsof -a -p "$pid" -d cwd -Fn 2>/dev/null | grep -qx "n$RUN/server" || continue
          # A hung JVM can ignore SIGTERM (run 10 did, and held the world's session.lock for the next run).
          kill "$pid"; sleep 15; kill -9 "$pid" 2>/dev/null || true; done ) & ;;
  esac
done || echo "Server exited with an error"
kill "$TIMER" 2>/dev/null || true
exec 3>&-
rm -f console.fifo
grep -E "Done \(|ERROR|Exception|Mixin apply failed|Missing or unsupported mandatory dependencies" boot.log | head -200 > boot-summary.txt || true
echo "Log: $RUN/server/boot.log  Summary: $RUN/server/boot-summary.txt"
