#!/usr/bin/env bash
# Boots a NeoForge client on a separate test game directory, into a fresh singleplayer world, and quits (#179).
# Never point it at a player's own instance: it copies mods and config in, it does not install into them.
#
#   pack/tools/boot-client.sh [GAME_DIR]            (default pack-run/client-test)
#
# Environment:
#   CLIENT_MODS     folder of mod jars to copy in (default pack-run/client/mods, what boot-test.sh installs)
#   CLIENT_CONFIG   folder to copy as config/ (default: the pack's pack/config)
#   CLIENT_EXTRA    extra jars to add, space-separated (e.g. a fresh exile_frontier.jar)
#   CLIENT_SKIP     jar name prefixes to leave out, space-separated
#   CLIENT_TIMEOUT  seconds before giving up (default 900)
#   CLIENT_TITLE_SHOT  ticks to hold the title screen before the world, saving screenshots/lens-title.png (default 0:
#                   none; 200 lets FancyMenu's layout and its fade settle)
#   CLIENT_XMX      heap ceiling (default 8G, the pack's floor, #1047)
#   CLIENT_JVM      extra JVM options, space-separated (e.g. "-Xlog:gc:file=gc.log" to measure the heap)
#   CLIENT_TOUR     an Exile Lens tour file to run instead of the one-shot boot tour (e.g. mods/exile-lens/tours/smooth.json,
#                   the singleplayer smoothness run, docs/memory-budget.md); the run passes when its first stop's screenshot is saved
#   CLIENT_DYNFPS=1 keep Dynamic FPS's throttling during a tour (default: off for tours, so an unfocused test window
#                   still measures the pack's frame rate; LensPerf's unfocused_pct column flags what is left)
#   CLIENT_OURS=0   leave out our own built mods (default: in, as boot-test.sh's BOOT_OURS; Exile Compat carries the
#                   Sable and Immersive Portals mixin fixes, so a full-pack client without it crashes at load, #637)
#
# The world is made by Exile Lens (mods/exile-lens, dev only, copied in from its build/libs jar) running tours/boot.json:
# it waits for the world, takes one screenshot and quits. The client refuses to start while another Minecraft client
# runs on this machine (one client slot). The player is offline (pack/tools/client-launch.py); no account is used.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
GAME="${1:-$ROOT/pack-run/client-test}"
# Absolute, so the -Dexile.lens.tours path below still names lens-tours after `cd "$GAME"` (a relative GAME_DIR
# reached the world but Exile Lens found no tour, took no screenshot and the run reported a failure, 2026-12-09).
mkdir -p "$GAME" && GAME="$(cd "$GAME" && pwd)"
MODS_FROM="${CLIENT_MODS:-$ROOT/pack-run/client/mods}"
CONFIG_FROM="${CLIENT_CONFIG:-$ROOT/pack/config}"
LENS_JAR="$(ls "$ROOT"/mods/exile-lens/build/libs/exile_lens-*.jar 2>/dev/null | grep -v sources | head -1 || true)"
TIMEOUT="${CLIENT_TIMEOUT:-900}"

# One modded Minecraft per machine (tools/game-slot): wait for the slot before booting.
"$ROOT/tools/game-slot/game-slot.sh" boot-client || exit 1
if [ "${EXILE_GAME_SLOTS:-1}" -le 1 ] && pgrep -f "^[^ ]*java .*-XstartOnFirstThread" >/dev/null; then
  echo "A Minecraft client is already running; boot-client.sh needs the client slot." >&2
  exit 2
fi
[ -d "$MODS_FROM" ] || { echo "No mods folder at $MODS_FROM (run boot-test.sh, or set CLIENT_MODS)" >&2; exit 1; }
[ -n "$LENS_JAR" ] || { echo "No Exile Lens jar: ./gradlew :exile-lens:build first" >&2; exit 1; }

mkdir -p "$GAME"
rm -rf "$GAME/mods" "$GAME/config" "$GAME/saves" "$GAME/screenshots"
mkdir -p "$GAME/mods"
cp "$MODS_FROM"/*.jar "$GAME/mods/"
if [ "${CLIENT_OURS:-1}" = 1 ]; then
  ours=""; stale=""
  for jar in "$ROOT"/mods/*/dist/*.jar "$ROOT"/mods/tide/versions/1.21.1-neoforge/build/libs/tide-neoforge-1.21.1-*.jar; do
    [ -f "$jar" ] || continue
    case "$(basename "$jar")" in exile_lens*|*-sources.jar) continue ;; esac
    [ "$(wc -c < "$jar")" -gt 1000 ] || continue   # an empty Stonecutter build of Tide
    cp "$jar" "$GAME/mods/" && ours+=" $(basename "$jar")"
    # A dist jar older than its mod's sources is a stale build: it crashes in ways the source no longer does
    # (a half-built Terramity, 30 Nov 2026, #668). Name it so the crash is not chased in the code.
    src="${jar%/dist/*}/src"
    if [ -d "$src" ] && [ -n "$(find "$src" -type f -newer "$jar" -print -quit)" ]; then
      stale+=" $(basename "$jar")"
    fi
  done
  [ -n "$stale" ] && echo "warning: built before their latest source change (run ./gradlew buildMods):$stale" >&2
  if [ -n "$ours" ]; then echo "Our mods:$ours"
  else echo "warning: no built jars in mods/*/dist (run ./gradlew buildMods): no Exile Compat, so Sable and Immersive Portals clash (#637)" >&2; fi
fi
for jar in ${CLIENT_EXTRA:-}; do cp "$jar" "$GAME/mods/"; done
# Last, so it also leaves out our own built jars (a half-ported mod in mods/*/dist).
for skip in ${CLIENT_SKIP:-}; do rm -f "$GAME/mods/$skip"*.jar && echo "Leaving out $skip"; done
cp "$LENS_JAR" "$GAME/mods/"
[ -d "$CONFIG_FROM" ] && cp -R "$CONFIG_FROM" "$GAME/config"
# A tour runs in a window the tester is not looking at. Dynamic FPS (the pack's, rightly) drops an unfocused or covered
# window to a few fps, so tour stops measured that instead of the pack: a flat ~14.8 fps median at any profile in 9 of
# 12 stops of the 1 Dec runs (#1333). Tours switch it off; CLIENT_DYNFPS=1 keeps the player's config.
if [ -n "${CLIENT_TOUR:-}" ] && [ "${CLIENT_DYNFPS:-0}" != 1 ]; then
  mkdir -p "$GAME/config" && echo '{"enabled": false}' > "$GAME/config/dynamic_fps.json"
fi
# Our data packs as a player's install has them: Moonlight's global data packs, mirrored on every boot. Exile Lens
# carries only exile-ores and exile-world, so without this a test world lacks exile-progression's overrides (recipe
# cuts, MineTorio's ore patches switched off), and perf runs measure worldgen the pack never ships (1 Dec 2026).
mkdir -p "$GAME/moonlight-global-datapacks"
for dp in "$ROOT"/datapacks/*/pack.mcmeta; do
  rsync -a --delete "$(dirname "$dp")/" "$GAME/moonlight-global-datapacks/$(basename "$(dirname "$dp")")/"
done
# The pack's shader pack, so a first launch that turns shaders on (the pack's iris.properties, or Exile Core's graphics
# profiles picking Ultra) finds it as a player's install would.
mkdir -p "$GAME/shaderpacks" && cp "$ROOT"/pack/shaderpacks/*.zip "$GAME/shaderpacks/" 2>/dev/null || true
# A fresh game directory opens the accessibility screen first; Exile Lens steps past it.
mkdir -p "$GAME/lens-tours"
cat > "$GAME/lens-tours/boot.json" <<'JSON'
{
  "_comment": "boot-client.sh: wait for the world, one screenshot, quit.",
  "render_distance": 8,
  "wait_ticks": 200,
  "setup": ["gamemode spectator"],
  "stops": [{"name": "boot", "commands": ["tp @s ~ ~10 ~ 0 20"], "wait_ticks": 200}]
}
JSON
TOUR=boot
if [ -n "${CLIENT_TOUR:-}" ]; then
  TOUR="$(basename "$CLIENT_TOUR" .json)"
  cp "$CLIENT_TOUR" "$GAME/lens-tours/$TOUR.json"
fi

CMD=()
while IFS= read -r arg; do CMD+=("$arg"); done < <(python3 "$ROOT/pack/tools/client-launch.py" "$GAME" --xmx "${CLIENT_XMX:-8G}")
# Exile Lens reads its tour from system properties, which go before the main class.
MAIN=0
for i in "${!CMD[@]}"; do [ "${CMD[$i]}" = "cpw.mods.bootstraplauncher.BootstrapLauncher" ] && MAIN=$i; done
JVM_EXTRA=(); [ -n "${CLIENT_JVM:-}" ] && read -r -a JVM_EXTRA <<< "$CLIENT_JVM"
CMD=("${CMD[@]:0:$MAIN}" ${JVM_EXTRA[@]+"${JVM_EXTRA[@]}"} "-Dexile.lens.tours=$GAME/lens-tours" "-Dexile.lens.autotour=$TOUR" "-Dexile.lens.seed=2027"
     "-Dexile.lens.titleshot=${CLIENT_TITLE_SHOT:-0}" "${CMD[@]:$MAIN}")

cd "$GAME"
rm -f boot-client.log
echo "Booting the client in $GAME (log: $GAME/boot-client.log)"
( "${CMD[@]}" > boot-client.log 2>&1 ) &
PID=$!
# With the display asleep (no monitor), NeoForge's early window shows an error dialog and waits forever: stop at once
# instead of holding the game slot until the timeout (two 45-minute hangs on 1 Dec).
( end=$((SECONDS + TIMEOUT))
  while [ $SECONDS -lt $end ] && kill -0 "$PID" 2>/dev/null; do
    if grep -q "Failed to find a primary monitor" boot-client.log 2>/dev/null; then
      echo "No display (asleep or locked?): stopping the client" >&2; break
    fi
    sleep 5
  done
  kill "$PID" 2>/dev/null ) &
TIMER=$!
wait "$PID" || echo "Client exited with an error"
kill "$TIMER" 2>/dev/null || true

grep -E "Exile Lens: (creating world|Saved screenshot)|Mixin apply failed|Missing or unsupported mandatory|ERROR.*(Mixin|mixin)|Crash report saved|This crash report" \
  boot-client.log > boot-client-summary.txt || true
if grep -q "Saved screenshot as lens-$TOUR" boot-client.log; then
  echo "Client reached a singleplayer world: $GAME/screenshots/"
else
  echo "Client did not reach a world; see $GAME/boot-client-summary.txt and $GAME/crash-reports/" >&2
  exit 1
fi
