#!/usr/bin/env bash
# Compile production against the pinned APIs. Shadow the clock, library and items in an isolated JVM only.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
root="${EXILE_OFFLINE_SOURCE:-$PWD}"
dev="$root/mods/exile-core/build/moddev"
jei="$game/mods/jei-1.21.1-neoforge-19.76.1.484.jar"
cp="$jei:$dev/artifacts/neoforge-21.1.267-merged.jar:$dev/artifacts/neoforge-21.1.267.jar:$root/mods/exile-core/dist/exile_core.jar:$root/libs/exile-rules/build/libs/exile-rules-0.1.0.jar:$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
compiler=(javac -J-Xmx164m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '')
"${compiler[@]}" -cp "$cp" -d "$out" "$core"/recipes/{Catalogue,Known}.java "$core"/compat/jei/JeiLibrary.java \
    "$root/$core/recipes/RecipeBook.java" "$root/$core/client/perf/PerfProfiles.java"
echo 'package net.minecraft; public class Util { static long n; public static long getNanos() { return n += 4000000L; } }' > "$out/Util.java"
"${compiler[@]}" -cp "$out:$cp" -d "$out/fixture" tools/perf/CheckCatalogue.java "$out/Util.java"
cd "$out"
for compact in false true; do
    for enabled in false true; do
        for unlocked in false true; do
            java -Dfixture.unlocked="$unlocked" -ea -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:MarkSweepAlwaysCompactCount=1 -Xmx128m \
                -cp "$out/fixture:$out:$cp" -Dexilecraft.compact="$compact" -Dexilecraft.optimize.ledgerItems="$enabled" \
                com.cybersicilian.exile_core.recipes.CheckCatalogue "$jei"
        done
    done
done
