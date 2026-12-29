#!/usr/bin/env bash
# Java 21, installed client and cached ModDev dependencies. No game or registry bootstrap.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the installed .minecraft directory}" && pwd)
root=${EXILE_OFFLINE_SOURCE:-$PWD}
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
if (( $# > 2 )); then echo "Expected GAME [NIGHTLY8_DIR]" >&2; exit 1; fi
python3 -B tools/perf/registry/inputs.py "$root" "$game" "$out" "${2:-}"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
coreJar="$game/mods/exile_core.jar"
if [[ -n ${2:-} ]]; then coreJar="$out/nightly.jar"; fi
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "${coreJar}"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
cp="$(paste -sd: "$out/inputs"):$cp"
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
compiler=(javac -J-Xmx168m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '')
"${compiler[@]}" -cp "$cp" -d "$out" "$root/$core"/compat/{DeferredScreens,StateTraitLayout,StateViews}.java \
    "$core"/compat/RegistrySuppliers.java "$core"/mixin/compat/{CompatMixinPlugin,registry/RegistrySuppliersMixin}.java \
    "$root"/tools/perf/frames/OfflineMixin.java "$root"/tools/perf/state-memory/Sizes.java
"${compiler[@]}" -cp "$out:$cp" -d "$out" "$root"/tools/perf/options/ModFileInfo.java \
    tools/perf/options/{LoadingModList,CheckOptimizationOptions}.java tools/perf/registry/CheckRegistrySuppliers.java
cd "$out"
jvm=(java -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -ea -Xmx156m)
"${jvm[@]}" -cp "$out:$cp" CheckOptimizationOptions
python3 -B - <<'PYTHON'
from zipfile import ZipFile
with ZipFile("probe.jar", "w") as jar:
    jar.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\nPremain-Class: Sizes\n\n")
    jar.write("Sizes.class")
PYTHON
jvm+=(-javaagent:probe.jar)
runs=("true stock" "true patch" "false patch" "false stock")
if [[ -n ${2:-} ]]; then
    runs=("true stock" "true published" "true patch" "false patch" "false published" "false stock")
    jvm+=(-Dtest.nightly8=true)
fi
for pair in "${runs[@]}"; do
    read -r compact mode <<< "$pair"
    echo "compact=$compact"
    path="$out:$cp"
    if [[ -n ${2:-} && $mode != patch ]]; then path="$coreJar:$path"; fi
    "${jvm[@]}" -cp "$path" -Dtest.compact="$compact" CheckRegistrySuppliers "$mode"
done
