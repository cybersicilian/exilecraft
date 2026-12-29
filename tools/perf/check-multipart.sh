#!/usr/bin/env bash
# Java 21, private client snapshots and cached ModDev dependencies. No game launch.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass a private .minecraft with pinned pack mods}" && pwd)
root=${EXILE_OFFLINE_SOURCE:-$PWD}
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
python3 -B tools/perf/multipart/inputs.py "$root" "$game" "$out"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$game"/mods/exile_core.jar "$(cat "$out/jar")"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
compiler=(javac -J-Xmx168m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '')
"${compiler[@]}" -cp "$cp" -d "$out" "$root/$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/client/perf/MultipartIndex.java "$core"/mixin/compat/{CompatMixinPlugin,ferritecore/MultipartIndexMixin,ferritecore/MultipartReloadMixin}.java \
    "$root"/tools/perf/frames/OfflineMixin.java
"${compiler[@]}" -cp "$out:$cp" -d "$out" "$root"/tools/perf/options/{ModFileInfo,LoadingModList}.java \
    "$root"/tools/perf/options/CheckOptimizationOptions.java tools/perf/multipart/*.java
cd "$out"
jvm=(java -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -Xmx128m -ea)
for mode in stock trial; do
    "${jvm[@]}" -cp "$out:$cp" WeaveMultipart "$mode"
    "${jvm[@]}" -cp "$out/$mode:$out:$cp" CheckMultipart "$mode"
done
