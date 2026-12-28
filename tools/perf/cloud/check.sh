#!/usr/bin/env bash
# Compile isolated production sources with the cached ModDev dependencies. No game or launcher.
set -euo pipefail
base=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$base/../../.." && pwd)
repo=${EXILE_SOURCE:-$root}
out=$(mkdir -p "${1:?Pass a fresh scratch output folder}" && cd "$1" && pwd)
cd "$repo"
dev="$repo/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
wild="mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/client"
cp="$out/classes:$repo/mods/exile-wilderness/build/classes/java/main:$repo/mods/exile-core/build/classes/java/main:$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/neoforge-21.1.267{,-merged,-client-extra-aka-minecraft-resources}.jar "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar; do
   [[ -f "$jar" ]] || exit 1
   cp="$cp:$jar"
done
if [[ ${2:-} != --run-only ]]; then
    mkdir -p "$out/classes"
    javac -J-Xmx256m -J-XX:ActiveProcessorCount=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out/classes" \
        "$root/$wild/sky/"{DeckBuffer,CloudDeck}.java "$wild/sky/"{DeckMesh,CloudGrid}.java "$wild/gpu/DrawStats.java" "$base/CheckDeck.java"
fi
if [[ ${2:-} == --compile-only ]]; then exit 0; fi
cd "$out"
PYTHONPATH="$repo/tools/perf" python3 -B "$base/measure.py" "$cp"
