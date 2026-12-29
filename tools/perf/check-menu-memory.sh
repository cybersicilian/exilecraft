#!/usr/bin/env bash
# Offline only. Java 21, same cached dependencies as check-native-rendering.sh.
set -euo pipefail
cd "$(dirname "$0")/../.."
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$deps"/org.jetbrains/annotations/24.1.0/*/*.jar "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar \
    "$deps"/maven.modrinth/curios/9.6.1+1.21.1/*/*.jar "$PWD/mods/exile-core/build/create-ponder/ponder-neoforge.jar" \
    "$PWD/mods/exile-core/build/sodium-api/sodium-neoforge-mod.jar" "$PWD/mods/exile-core/dist/exile_core.jar"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - "$out" <<'PY'
import json,sys
from pathlib import Path
config=json.loads(Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
names=["sodium.SpareArenaAccess","sodium.SpareArenaMixin"]
assert all(config["client"].count(n)==1 and n not in config["mixins"] for n in names)
subset={k:config[k] for k in ["package","minVersion","compatibilityLevel","required"]}
Path(sys.argv[1],"spare.json").write_text(json.dumps(dict(subset,mixins=names)))
root=json.loads(Path("mods/exile-core/src/main/resources/exile_core.mixins.json").read_text())
assert config["client"].count("sodium.UploadPacingMixin")==1
assert root["client"].count("perf.CompactFrameLimitMixin")==1
assert root["client"].count("perf.PressureParticlesMixin")==1
names=["compat.sodium.UploadPacingMixin","perf.CompactFrameLimitMixin","perf.PressureParticlesMixin","perf.CompactDistanceMixin"]
Path(sys.argv[1],"pacing.json").write_text(json.dumps(dict(subset,package=root["package"],mixins=names)))
PY
javac -J-Xmx384m -J-XX:ActiveProcessorCount=2 --release 21 -proc:none -sourcepath '' -cp "$cp" -d "$out" libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/perf/FpsWatch.java \
    "$core"/client/perf/CompactPacing.java "$core"/client/perf/{HighSeasDefaults,MenuMemory,MenuHeap,SpareBuffers,PerfClient,CavePostChain,TargetBindings,CaptureTarget,TransitionStorage}.java \
    "$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/mixin/compat/{CompatMixinPlugin,sodium/SpareArenaAccess,sodium/SpareArenaMixin,sodium/UploadPacingMixin}.java "$core"/mixin/perf/{CompactFrameLimitMixin,CompactDistanceMixin,PressureParticlesMixin}.java \
    "$core"/client/perf/{LayerCache,PerfProfiles,PerfSettings,PackedMeshes,MachineMeshTicks}.java "$core"/look/client/LookBaker.java \
    "$core"/client/ExileClient.java "$core"/cue/client/{WorldCues,MadeRenderer,HandedRenderer,TellRenderer}.java "$core"/cue/Cue.java \
    tools/perf/{frames/OfflineMixin,CheckPacing,CheckAdaptive,CheckPacingHooks,CheckSpares,CheckMenuHeap,CheckWorldCues}.java
cues=com.cybersicilian.exile_core.cue.client.CheckWorldCues
java -ea -Xmx192m -XX:ActiveProcessorCount=2 -cp "$out:$cp" "$cues" prepare "$out/fixture"
java -ea -Xmx192m -XX:ActiveProcessorCount=2 "-Xlog:class+load=info:file=$out/classes.log" \
    -cp "$out/fixture:$out:$cp" "$cues" "$out/classes.log"
(cd "$out"; java -Xmx256m -XX:ActiveProcessorCount=1 -ea -cp "$out:$cp" CheckSpares)
(cd "$out"; java -Xmx256m -XX:ActiveProcessorCount=2 -ea -cp "$out:$cp" CheckPacingHooks)
(cd "$out"; java -ea -Xmx192m -XX:ActiveProcessorCount=2 -Dexilecraft.compact=true -cp "$out:$cp" com.cybersicilian.exile_core.client.perf.CheckAdaptive)
for compact in false true; do
    for light in false true; do
        java -ea -Xmx128m -XX:ActiveProcessorCount=2 -cp "$out:$cp" "-Dexilecraft.compact=$compact" \
            "-Dexilecraft.optimize.lightEffects=$light" com.cybersicilian.exile_core.client.perf.CheckPacing
    done
done
check=com.cybersicilian.exile_core.client.perf.CheckMenuHeap
java -ea -Xmx128m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -cp "$out" "$check" cancel
for setting in -XX:+UseSerialGC -XX:MinHeapFreeRatio=20 -XX:-G1PeriodicGCInvokesConcurrent; do
    java -ea -Xmx128m -XX:ActiveProcessorCount=2 "$setting" -cp "$out" "$check" skip
done
if [[ "${1:-}" == --measure ]]; then
    for retained in 816 738; do
        for choice in on off; do
            java -Xms128m -Xmx1024m -XX:ActiveProcessorCount=3 -XX:+UseG1GC -XX:+UseStringDeduplication \
                -Xlog:gc -ea -cp "$out" "$check" "$choice" "$retained"
        done
    done
fi
if [[ "${1:-}" == --physical ]]; then
    probe="$PWD/tools/perf/menu_footprint.py"
    (cd "$out"; python3 -B "$probe" "$out")
fi
