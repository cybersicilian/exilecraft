#!/usr/bin/env bash
# Replay only the lifecycle handlers. No game, world, launcher or profile writes.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
root="${EXILE_OFFLINE_SOURCE:-$PWD}"
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$root"/mods/exile-*/dist/exile_*.jar "$game"/mods/appliedenergistics2-*.jar \
    "$deps"/org.jetbrains/annotations/24.1.0/*/*.jar "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
sources=(
    mods/exile-command/src/main/java/com/cybersicilian/exile_command/role/growth/BuildCrafts.java
    mods/exile-compat/src/main/java/com/cybersicilian/exile/compat/cctweaked/TabsOnDemand.java
    "$core"/compat/MachineRuns.java
    "$core"/compat/ae2/Ae2Screens.java
    "$core"/critters/client/SpecimenCaseRenderer.java
    "$core"/dressing/OreDressing.java
    "$core"/hints/client/HintCards.java
    "$core"/holder/client/CritterJarRenderer.java
    "$core"/hud/client/HudPlate.java
    "$core"/ledger/client/SketchCarry.java
    "$core"/progress/ProgressTriggers.java
    "$core"/quern/Grinding.java
    "$core"/recipes/Patterns.java
    "$core"/sky/client/ClientSky.java
    "$core"/stock/MetalStock.java
    mods/exile-frontier/src/main/java/com/cybersicilian/exile_frontier/client/SpecimenGlassRenderer.java
    mods/exile-legends/src/main/java/com/cybersicilian/exile_legends/reeve/client/PosterPainter.java
    mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/atlas/AtlasFinder.java
    mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/atlas/SurveyReadings.java
)
javac -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -J-Xmx192m --release 21 -proc:none -sourcepath '' \
    -cp "$cp" -d "$out" "${sources[@]}" tools/perf/CheckReentry.java
java -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -Xmx96m -cp "$out:$cp" CheckReentry "$out"
