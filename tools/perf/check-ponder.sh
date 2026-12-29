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
python3 -B tools/perf/ponder/inputs.py "$PWD" "$root" "$game" "$out" "${2:?Pass the published .8 directory}"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$out"/exile_core.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
cp="$(paste -sd: "$out/inputs"):$cp"
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
compiler=(javac -J-Xmx168m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '')
"${compiler[@]}" -cp "$cp" -d "$out" "$root/$core"/compat/{DeferredScreens,StateTraitLayout,StateViews}.java \
    "$core"/compat/RegistrySuppliers.java "$core"/mixin/compat/{CompatMixinPlugin,registry/SceneSuppliersMixin}.java \
    "$root"/tools/perf/frames/OfflineMixin.java
"${compiler[@]}" -cp "$out:$cp" -d "$out" "$root"/tools/perf/options/ModFileInfo.java \
    "$root"/tools/perf/options/{LoadingModList,CheckOptimizationOptions}.java tools/perf/ponder/*.java
tests="$PWD/tools/perf/ponder"
cd "$out"
jvm=(java -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -ea -Xmx160m -cp "$out:$cp")
for profile in compact standard; do
    for mode in stock patch; do
        log="$profile-$mode.log"
        "${jvm[@]}" -Xlog:class+load=info:stdout CheckScenes "$profile" "$mode" > "$log" || {
            tail -8 "$log"
            exit 1
        }
        grep '^RESULT' "$log"
    done
    python3 -B "$tests/compare.py" "$profile"
done
