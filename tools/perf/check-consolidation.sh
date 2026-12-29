#!/usr/bin/env bash
# Isolated Java 21. Optional second argument is a Java 25 home for paired object-header smoke tests.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass a staged .minecraft with a populated Every Compat cache}" && pwd)
dev=$PWD/mods/exile-core/build/moddev
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
compat=mods/exile-compat/src/main/java/com/cybersicilian/exile/compat/unload
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt"):$PWD/mods/exile-core/build/classes/java/main"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar \
    "$game"/mods/{exile_core,iris-neoforge-*}.jar "$PWD"/libs/exile-rules/build/libs/*.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 -B - mods/exile-core/src/main/resources/exile_core.mixins.json > "$out/consolidation.json" <<'PY'
import json,sys
c=json.load(open(sys.argv[1]))
names=['perf.FurnitureLeavesMixin','perf.TextureOwnershipMixin']
assert all(c['client'].count(n)==1 and n not in c['mixins'] for n in names)
json.dump(dict(package=c['package'],required=True,compatibilityLevel='JAVA_21',minVersion='0.8',mixins=names),sys.stdout)
PY
extra=()
if [[ -f "$core/client/perf/WindowsTrial.java" ]]; then
    extra=("$core/client/perf/WindowsTrial.java" "$core"/net/{TrialSample,TrialInbox}.java)
fi
javac "${extra[@]}" -J-Xmx280m -J-XX:ActiveProcessorCount=1 --release 21 -proc:none -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/client/perf/{FurnitureLeaves,SessionTextures,SharedText,ModelFiles,CompactPacing,FrameWatch,FrameEvents,ClientFrameTrace,StateOccupancy,StateSlots,PlayCapture,PlayRequest,PlayFrames,PlayRecorder,WindowsMemory}.java \
    "$core"/budget/RecipeText.java "$core"/chemistry/MakeupData.java "$core"/mixin/compat/modernfix/ResourceAccess.java \
    "$core"/mixin/perf/{FurnitureLeaves,TextureOwnership}Mixin.java "$compat"/{CutIds,CutAudit}.java \
    tools/perf/{frames/OfflineMixin,CheckConsolidation}.java
table="$PWD/pack/config/exile_compat/unload.json"
hc="$game/dynamic-resource-pack-cache/everycomp-dynamic_resources/assets/everycomp/blockstates/hc"
cd "$out"
opts=(-ea -Xmx256m -XX:ActiveProcessorCount=1 -cp "$out/woven:$out:$cp")
java "${opts[@]}" CheckConsolidation
for profile in false true; do
    for on in false true; do
        echo "compact=$profile trial=$on"
        java "${opts[@]}" -Dexilecraft.compact=$profile -Dexile.unload.audit=$on \
            -Dexilecraft.experiment.recipeScalars=$on -Dexilecraft.experiment.furnitureLeaves=$on -Dexilecraft.experiment.sessionTextures=$on \
            CheckConsolidation "$table" "$hc"
    done
done
if [[ -n ${2:-} ]]; then
    runtime="$2/bin/java"
    [[ "$runtime" = /* && -x "$runtime" ]] || { echo "Expected an absolute Java 25 home" >&2; exit 2; }
    for headers in - +; do
        info=$("$runtime" -Xmx128m -XX:ActiveProcessorCount=1 -XX:"${headers}"UseCompactObjectHeaders -XX:+PrintFlagsFinal -version 2>&1)
        grep -E 'version "25[."]|UseCompactObjectHeaders' <<< "$info"
        grep -qE 'version "25[."]' <<< "$info"
        for profile in false true; do
            "$runtime" "${opts[@]}" -XX:"${headers}"UseCompactObjectHeaders -Dexilecraft.compact=$profile \
                -Dexilecraft.experiment.recipeScalars=true -Dexilecraft.experiment.furnitureLeaves=true \
                -Dexilecraft.experiment.sessionTextures=true CheckConsolidation "$table" "$hc"
        done
    done
fi
