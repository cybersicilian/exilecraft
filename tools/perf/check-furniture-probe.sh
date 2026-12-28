#!/usr/bin/env bash
# Offline parser replay, no game launch. Use Java 21 and the existing NeoForge dev cache.
set -euo pipefail
src=$(cd "$(dirname "$0")" && pwd)
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
dev="$PWD/mods/exile-core/build/moddev"
cp="$dev/artifacts/neoforge-21.1.267-merged.jar:$dev/artifacts/neoforge-21.1.267.jar:$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
javac -J-XX:ActiveProcessorCount=1 -J-Xmx256m --release 21 -proc:none -sourcepath '' -cp "$cp" \
    -d "$out" "$src/FurnitureProbe.java" "$src/CheckFurnitureProbe.java"
cd "$out"
java -ea -Xmx256m -XX:ActiveProcessorCount=1 -cp "$out:$cp" lab.exile.CheckFurnitureProbe \
    "$game/dynamic-resource-pack-cache/everycomp-dynamic_resources/assets/everycomp/blockstates/hc"
