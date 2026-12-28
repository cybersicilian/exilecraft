#!/usr/bin/env bash
# Isolated Java 21 client-side pixel replay. Does not boot a game.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the installed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
cp="$tmp:$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar "$game"/mods/exile_core.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$cp:$jar"
done
javac -J-Xmx300m -J-XX:ActiveProcessorCount=2 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$tmp" \
    libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/perf/*.java \
    "$core"/client/perf/{ExactFloats,PackedMeshes,CompactSprites,PerfProfiles,StaticSprite,PanoramaCopies}.java \
    tools/perf/{CheckLargeSprites,CheckVertexNumbers,CheckCompactMeshes,InstalledAssets}.java
profiles="$PWD/mods/exile-core/src/main/resources/assets/exile_core/perf/profiles.json"
cd "$tmp"
java -ea -Xmx384m -XX:ActiveProcessorCount=2 -cp "$cp" com.cybersicilian.exile_core.client.perf.CheckLargeSprites "$profiles" "$game/mods"
java -ea -Xmx256m -XX:ActiveProcessorCount=2 -cp "$cp" CheckCompactMeshes
java -ea -Xmx256m -XX:ActiveProcessorCount=2 -cp "$cp" CheckVertexNumbers "$game"/mods/celestech-*.jar
