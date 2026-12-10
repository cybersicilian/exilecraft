#!/usr/bin/env bash
# Plans the capitals on flat ground and prints them as JSON (city/CityDump), with no Minecraft and no Gradle: the city
# planner is plain Java plus Gson. Usage: tools/capitals/plan.sh [seed] [style id] [layout json] > plan.json
# A layout given replaces the style's, to see a people's city laid out another way; a terraced one (#2264) also prints
# each cell's ground height ("heights", base 36) and marks terrace edges '|' and stairs '^' on the map:
#   tools/capitals/plan.sh 2027 starwatch '{"kind": "terraces", "rings": [0.62, 0.34], "spokes": 8, "plaza": 7, "step": 6}'
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SEED="${1:-2027}"
ONLY="${2:-}"
LAYOUT="${3:-}"
GSON="$(find "$HOME/.gradle/caches/modules-2/files-2.1/com.google.code.gson/gson" -name 'gson-2.1*.jar' ! -name '*sources*' | sort | tail -1)"
OUT="${TMPDIR:-/tmp}/exile-city-classes"
SRC="$ROOT/mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/city"
mkdir -p "$OUT"
javac -nowarn -d "$OUT" -cp "$GSON" "$SRC"/*.java
java -cp "$OUT:$GSON" com.cybersicilian.exile_wilderness.city.CityDump \
  "$ROOT/mods/exile-wilderness/src/main/resources/data/exile_wilderness/exile/capitals" "$SEED" "$ONLY" ${LAYOUT:+"$LAYOUT"}
