#!/usr/bin/env bash
# Java 21, private client snapshots and cached ModDev dependencies. No game launch.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass a private .minecraft with its FerriteCore settings}" && pwd)
root=${EXILE_OFFLINE_SOURCE:-$PWD}
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
python3 -B tools/perf/state-views/inputs.py "$root" "$game" "$out" "${@:2}"
cp="$(cat "$out/jars"):$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$game"/mods/exile_core.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
compiler=(javac -J-Xmx168m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '')
"${compiler[@]}" -cp "$cp" -d "$out" "$root/$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout}.java \
    "$core"/client/perf/{DeferredPropertyViews,StateVariant}.java "$core"/compat/StateViews.java "$core"/mixin/compat/{CompatMixinPlugin,ferritecore/StateViewsMixin,ferritecore/ViewFactoryMixin,ferritecore/PropertyLayoutMixin}.java \
    "$root"/tools/perf/{frames/OfflineMixin,state-memory/Sizes}.java
"${compiler[@]}" -cp "$out:$cp" -d "$out" "$root"/tools/perf/options/{ModFileInfo,LoadingModList}.java \
    tools/perf/options/CheckOptimizationOptions.java tools/perf/state-views/*.java
cd "$out"
python3 -B - <<'PY'
import zipfile
with zipfile.ZipFile("probe.jar","w") as z:
    z.writestr("META-INF/MANIFEST.MF","Manifest-Version: 1.0\nPremain-Class: Sizes\n\n")
    z.write("Sizes.class")
PY
jvm=(java -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:CICompilerCount=2 -Xbatch -ea -cp "$out:$cp")
"${jvm[@]}" -XX:TieredStopAtLevel=1 -Xmx128m CheckOptimizationOptions
run=(java -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:CICompilerCount=2 -Xbatch -ea -Xmx192m -javaagent:probe.jar)
if [[ -f exile_core.jar ]]; then
    for mode in stock published; do
        "${run[@]}" -Dtest.published=true -cp "$out/exile_core.jar:$out:$cp" LoadViews "$mode"
    done
else
    "${run[@]}" -cp "$out:$cp" LoadViews stock
fi
"${run[@]}" -cp "$out:$cp" LoadViews patch
