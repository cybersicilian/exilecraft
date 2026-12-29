#!/usr/bin/env bash
# Java 21, private client snapshots and cached ModDev dependencies. No game launch.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass a private .minecraft with FerriteCore and Handcrafted}" && pwd)
root=${EXILE_OFFLINE_SOURCE:-$PWD}
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
case ${2:-} in
    "") modes=(stock faces); placed=false ;;
    --bytes) modes=(stock packed packedStandard faces packedShared); placed=true ;;
    --elements|--generated) modes=(stock order elements combined); placed=true ;;
    --winding|--paired) modes=(stock order faces both); placed=true ;;
    *) echo "Expected GAME [--bytes | --winding | --paired | --elements | --generated]" >&2; exit 1 ;;
esac
python3 -B tools/perf/quad-pool/inputs.py "$root" "$game" "$out" "$placed" "${2:-}"
sample=(-Dtest.generated=false)
if [[ ${2:-} == --generated ]]; then
    python3 -B tools/perf/quad-pool/generated.py "$game" "$out/subset"
    sample=(-Dtest.generated=true)
fi
cp="$(cat "$out/extra"):$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$game"/mods/exile_core.jar "$(cat "$out/jar")" "$(cat "$out/models")"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
compiler=(javac -J-Xmx168m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '')
"${compiler[@]}" -cp "$cp" -d "$out" "$root/$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/client/perf/{SharedFaces,FaceOrder,ElementFaces}.java "$core"/mixin/compat/{CompatMixinPlugin,ferritecore/QuadFacesMixin,neoforge/FaceBytesMixin,neoforge/FaceOrderMixin,neoforge/ElementFacesMixin}.java \
    "$root"/tools/perf/{frames/OfflineMixin,state-memory/Sizes}.java
"${compiler[@]}" -cp "$out:$cp" -d "$out" "$root"/tools/perf/options/{ModFileInfo,LoadingModList}.java \
    tools/perf/options/CheckOptimizationOptions.java tools/perf/quad-pool/*.java
cd "$out"
python3 -B - <<'PY'
import zipfile
with zipfile.ZipFile("probe.jar","w") as z:
    z.writestr("META-INF/MANIFEST.MF","Manifest-Version: 1.0\nPremain-Class: Sizes\n\n")
    z.write("Sizes.class")
PY
jvm=(java -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:CICompilerCount=2 -Xbatch -ea)
"${jvm[@]}" -cp "$out:$cp" -XX:TieredStopAtLevel=1 -Xmx128m CheckOptimizationOptions
jvm+=("-Dtest.placed=$placed")
if [[ ${2:-} == --bytes ]]; then jvm+=(-Dtest.faceBytes=true); fi
for mode in "${modes[@]}"; do
    "${jvm[@]}" -cp "$out:$cp" -XX:TieredStopAtLevel=1 -Xmx128m WeavePool "$mode"
    if [[ ${2:-} == --paired || ${2:-} == --elements || ${2:-} == --generated ]]; then continue; fi
    "${jvm[@]}" -cp "$out/$mode:$out:$cp" -Xmx224m -javaagent:probe.jar CheckPool "$mode" "$(cat models)"
done
if [[ ${2:-} == --bytes ]]; then
    "${jvm[@]}" -cp "$out/stock:$out:$cp" -Xmx96m FaceReads
    "${jvm[@]}" -cp "$out/unknown:$out/packedShared:$out:$cp" -Xmx96m CheckPool extra
    "${jvm[@]}" -cp "$out/packed:$out:$cp" -Xmx128m -javaagent:probe.jar CheckElements
    exit
fi
if [[ ${2:-} == --elements || ${2:-} == --generated ]]; then
    "${jvm[@]}" -cp "$out/site:$out/stock:$out:$cp" -Xmx96m CheckElements site false
    "${jvm[@]}" -cp "$out/site:$out/combined:$out:$cp" -Xmx96m CheckElements site true
    "${jvm[@]}" -cp "$out/unknown:$out/stock:$out:$cp" -Xmx96m CheckElements extra
    "${jvm[@]}" -cp "$out/stock:$out:$cp" -Xmx128m -javaagent:probe.jar CheckElements
    "${jvm[@]}" "${sample[@]}" -Dtest.elements=true -cp "$out/stock:$out:$cp" -Xmx224m CompareBakes "$(cat models)"
    exit
fi
if [[ ${2:-} == --paired ]]; then
    "${jvm[@]}" -cp "$out/stock:$out:$cp" -Xmx224m CompareBakes "$(cat models)"
    exit
fi
"${jvm[@]}" -cp "$out/unknown:$out/faces:$out:$cp" -XX:TieredStopAtLevel=1 -Xmx96m CheckPool extra
if [[ "$placed" == true ]]; then
    for builder in stock faces; do
        "${jvm[@]}" -cp "$out/$builder:$out:$cp" -Xmx112m CheckWinding "$builder"
    done
fi
