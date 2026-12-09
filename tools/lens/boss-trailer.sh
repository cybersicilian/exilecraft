#!/usr/bin/env bash
# The boss trailer end to end: writes the shoot (tools/lens/make_boss_trailer.py), gathers its mods and config, films
# it in a real NeoForge install with shaders (pack/tools/boot-client.sh, through the game slot) and cuts the film
# (tools/lens/cut.py tools/lens/boss-trailer.json) to pack-run/films/boss-trailer.mp4.
#
#   tools/lens/boss-trailer.sh            shoot and cut
#   tools/lens/boss-trailer.sh cut        cut again from the last shoot's recordings
#
# Build first, in one build: python3 tools/game-slot/build.py :exile-commons:jar :exile-core:jar :exile-frontier:jar
# :exile-wilderness:jar :exile-lens:jar. The mods are the bosses pack's (pack/slim/bosses.toml) plus what the shoot needs:
#   - Exile Wilderness: Exile Lens's world data places structures with its globe_spread; without it the world won't load.
#   - Iris and Sodium (from TRAILER_INSTALL, a pack install that has them): "/graphics ultra" turns on Exile Lantern.
# The config is the pack's plus the iris.properties a player's install gets from Default Options (it selects
# ExileLantern.zip; Exile Core turns shaders on and off but selects no pack) and a 960x540 window (1920x1080 frames on
# a Retina screen; NeoForge's early window sets the size, from fml.toml).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
INSTALL="${TRAILER_INSTALL:-$ROOT/../fg27-build/instances/fg27-0.2.0}"
MODS="$ROOT/pack-run/trailer-mods"
CONF="$ROOT/pack-run/trailer-config"
GAME="$ROOT/pack-run/trailer"

if [ "${1:-}" != cut ]; then
  python3 "$ROOT/tools/lens/make_boss_trailer.py"
  rm -rf "$MODS" "$CONF"
  mkdir -p "$MODS"
  for m in exile-commons:exile_commons exile-core:exile_core exile-frontier:exile_frontier exile-wilderness:exile_wilderness; do
    jar="$(ls "$ROOT/mods/${m%%:*}/build/libs/${m##*:}"-*.jar 2>/dev/null | grep -v sources | head -1 || true)"
    [ -n "$jar" ] || { echo "No built ${m##*:} jar: build it first (see the top of this script)" >&2; exit 1; }
    cp "$jar" "$MODS/${m##*:}.jar"
  done
  cp "$ROOT/mods/monster-expansion/dist/monsterexpansion.jar" "$MODS/"
  for lib in geckolib-neoforge player-animation-lib iris-neoforge sodium-neoforge; do
    jar="$(ls "$INSTALL"/mods/$lib-*.jar 2>/dev/null | head -1 || true)"
    [ -n "$jar" ] || { echo "No $lib jar in $INSTALL/mods (set TRAILER_INSTALL to a pack install)" >&2; exit 1; }
    cp "$jar" "$MODS/"
  done
  cp -R "$ROOT/pack/config" "$CONF"
  cp "$ROOT/pack/config/defaultoptions/extra/config/iris.properties" "$CONF/iris.properties"
  printf 'earlyWindowWidth = 960\nearlyWindowHeight = 540\n' > "$CONF/fml.toml"
  rm -rf "$GAME/recordings"
  CLIENT_MODS="$MODS" CLIENT_CONFIG="$CONF" CLIENT_OURS=0 CLIENT_TIMEOUT=3600 \
    CLIENT_TOUR="$ROOT/mods/exile-lens/tours/boss-trailer.json" caffeinate -d "$ROOT/pack/tools/boot-client.sh" "$GAME"
fi
python3 "$ROOT/tools/lens/cut.py" "$ROOT/tools/lens/boss-trailer.json"
