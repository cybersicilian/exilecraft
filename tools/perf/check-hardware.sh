#!/usr/bin/env bash
# No Gradle or game. Optional second argument --gl opens one hidden window for the driver check.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the installed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
wild=mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/client
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
unzip -p "$game"/mods/sodium-neoforge-0.8.13+mc1.21.1.jar 'META-INF/jarjar/*-mod.jar' > "$tmp/sodium.jar"
cp="$tmp:$tmp/sodium.jar:$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar "$game"/mods/{exile_core,exile_wilderness,iris-neoforge-*,create_submarine-*}.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$cp:$jar"
done
javac -J-Xmx384m -J-XX:ActiveProcessorCount=2 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$tmp" \
    libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/perf/*.java \
    "$core"/client/perf/CompactPacing.java "$core"/client/perf/{PerfClient,PerfProfiles,GeneratedTexture,HardwareProbe,HighSeasDefaults,SodiumPerfPage,MenuMemory,MenuHeap,CavePostChain,TargetBindings,CaptureTarget,TransitionStorage}.java \
    "$core"/ledger/client/InkFlow.java "$wild"/AtlasPaper.java "$wild"/gpu/{DrawStats,WorldTimings}.java \
    "$wild"/sky/{CloudGrid,DeckMesh,DeckBuffer,CloudDeck}.java "$wild"/migrants/{BirdShape,BirdBatch,Flocks,FlockRenderer}.java \
    tools/perf/{CheckBirds,CheckCloudGrid,CheckFlockGL,CheckWorldTimings,CheckHighSeas,CheckGraphicsBudget}.java
profiles="$PWD/mods/exile-core/src/main/resources/assets/exile_core/perf/profiles.json"
cd "$tmp"
jvm=(-ea -Xmx256m -XX:ActiveProcessorCount=2 -cp "$cp")
pkg=com.cybersicilian.exile_wilderness.client
java "${jvm[@]}" com.cybersicilian.exile_core.client.perf.CheckGraphicsBudget \
    "$profiles"
for profile in fresh existing off; do
    java "${jvm[@]}" com.cybersicilian.exile_core.client.perf.CheckHighSeas "$profile"
done
java "${jvm[@]}" "$pkg.migrants.CheckBirds"
for mode in true false; do
    java "${jvm[@]}" -Dexilecraft.optimize.cloudVectors="$mode" "$pkg.sky.CheckCloudGrid" | tee "$tmp/$mode"
done
cmp "$tmp/true" "$tmp/false"
if [[ ${2:-} == --gl ]]; then
    if [[ $(uname -s) == Darwin ]]; then jvm+=(-XstartOnFirstThread); fi
    java "${jvm[@]}" -Dexilecraft.optimize.gpuTimers=true "$pkg.migrants.CheckFlockGL"
fi
