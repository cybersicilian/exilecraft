#!/usr/bin/env bash
# Offline Java 21 only. No game, agent attachment to a client or registry bootstrap.
set -euo pipefail
cd "$(dirname "$0")/../.."
if (( $# > 3 )) || [[ $# -gt 1 && $2 != --stack ]]; then
    echo "Expected GAME [--stack [NIGHTLY8_DIR]]" >&2
    exit 1
fi
game=$(cd "${1:?Pass the installed .minecraft directory}" && pwd)
root=${EXILE_OFFLINE_SOURCE:-$PWD}
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$game"/mods/{architectury-13.0.12-neoforge,oritech-neoforge-1.21.1-1.2.14,owo-lib-neoforge-*,exile_core}.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 -B - "$out" <<'PY'
from pathlib import Path
import json, sys
config = json.loads(Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
for name, hook in [("selector","neoforge.SelectorCapacityMixin"), ("traits","neoforge.StateTraitsMixin"),
                   ("slots","neoforge.StateSlotsMixin"),
                   ("screens","oritech.DeferredScreensMixin")]:
    assert config["client"].count(hook) == 1 and hook not in config["mixins"]
    mini = {k: config[k] for k in ("required","minVersion","package","compatibilityLevel")}
    mini["mixins"] = [hook]
    (Path(sys.argv[1]) / (name+".json")).write_text(json.dumps(mini))
PY
compiler=(javac -J-Xmx180m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '')
"${compiler[@]}" -cp "$cp" -d "$out" "$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/client/perf/{StateSlots,StateTraits,StateOccupancy,FrameEvents}.java "$core"/mixin/compat/CompatMixinPlugin.java \
    "$core"/mixin/compat/oritech/DeferredScreensMixin.java "$core"/mixin/compat/neoforge/{StateSlots,StateTraits,SelectorCapacity}Mixin.java \
    "$root/tools/perf/frames/OfflineMixin.java" tools/perf/state-memory/*.java
"${compiler[@]}" -cp "$out:$cp" -d "$out/options" tools/perf/options/{CheckOptimizationOptions,CheckSlotPins}.java "$root"/tools/perf/options/{LoadingModList,ModFileInfo}.java
if [[ ${2:-} == --stack ]]; then
    python3 -B tools/perf/state-memory/stack.py "$game" "$out" "${@:3}"
    "${compiler[@]}" -cp "$out:$cp" -d "$out" "$root/$core"/client/perf/{ClientStateId,ShapeCaches,PhysicsRows}.java \
        "$root/$core"/mixin/compat/{neoforge/StateIdMixin,sable/SharedPhysicsMixin,ferritecore/ShapeCacheMixin}.java
fi
settings="$root/tools/perf/play.jfc"
cd "$out"
python3 -B - <<'PY'
import zipfile
with zipfile.ZipFile("probe.jar","w") as z:
    z.writestr("META-INF/MANIFEST.MF","Manifest-Version: 1.0\nPremain-Class: Sizes\n\n")
    z.write("Sizes.class")
PY
jvm=(java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1 -Xmx160m -XX:+UseSerialGC -ea)
"${jvm[@]}" -cp "$out/options:$out:$cp" CheckOptimizationOptions
for test in CheckSelectors CheckTraits; do
    "${jvm[@]}" -javaagent:probe.jar -cp "$out:$cp" "$test"
done
if [[ ${2:-} == --stack ]]; then
    "${jvm[@]}" -cp "$out/options:$out:$cp" CheckSlotPins
    probe=com.cybersicilian.exile_core.client.perf.CheckOccupancy
    "${jvm[@]}" -cp "$out:$cp" "$probe" "$settings" false
    "${jvm[@]}" -Dexilecraft.diagnostic.stateOccupancy=true -cp "$out:$cp" "$probe" "$settings" true
    if (( $# == 3 )); then
        "${jvm[@]}" -javaagent:probe.jar -cp "$out/exile_core.jar:$out:$(cat stack.cp):$cp" \
            -Dtest.published="$out/exile_core.jar" CheckTraits stack-*.json
    fi
    "${jvm[@]}" -javaagent:probe.jar -cp "$out:$(cat stack.cp):$cp" -Dtest.occupancy="$settings" CheckTraits stack-*.json
    java -ea -XX:ActiveProcessorCount=1 -Xbatch -XX:CICompilerCount=2 -XX:+UseSerialGC -Xmx96m -cp "$out:$cp" CheckSlots
    java -ea -XX:ActiveProcessorCount=1 -Xbatch -XX:CICompilerCount=2 -XX:+UseSerialGC -Xmx96m -javaagent:probe.jar -cp "$out:$cp" CheckLighting
fi
for mode in stock patch full; do
    args=("$mode")
    if [[ "$mode" == full ]]; then args=(patch link); fi
    "${jvm[@]}" -Xlog:class+load=info:file="$mode.log" -cp "$out:$cp" CheckScreens "${args[@]}"
    count=$(grep -c 'rearth.oritech.client.ui.*Screen source' "$mode.log" || true)
    echo "$mode loaded screens $count"
    if [[ "$mode" == patch ]]; then [[ "$count" == 0 ]]; else [[ "$count" == 21 ]]; fi
done
