#!/usr/bin/env bash
# Java 21 weaves the installed providers. Optional Java 25 sees only data-only test classes.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?pass the .minecraft directory}" && pwd)
nightly=$(cd "${2:?pass the published .8 directory}" && pwd)
root=${EXILE_OFFLINE_SOURCE:-$PWD}
jdk=${3:-}
if [[ -n $jdk && ( $jdk != /* || ! -x $jdk/bin/java ) ]]; then echo "Expected absolute JDK 25 home" >&2; exit 2; fi
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services" "$out/measure"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
(
    cd "$root"
    python3 -B tools/perf/state-memory/stack.py "$game" "$out" "$nightly"
    python3 -B tools/perf/quad-pool/inputs.py "$root" "$game" "$out" false
)
cp="$(cat "$out/stack.cp"):$(cat "$out/extra"):$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$game"/mods/architectury-13.0.12-neoforge.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
javac -J-Xmx168m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' \
    -cp "$cp" -d "$out" "$root/tools/perf/frames/OfflineMixin.java" "$root/tools/perf/state-memory/Sizes.java" \
    "$root/$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$root/$core"/client/perf/{StateTraits,StateSlots,ClientStateId,PhysicsRows,ShapeCaches}.java \
    "$root/$core"/mixin/compat/{CompatMixinPlugin,neoforge/StateIdMixin,sable/SharedPhysicsMixin,ferritecore/ShapeCacheMixin,neoforge/StateSlotsMixin,neoforge/StateTraitsMixin}.java \
    "$core"/client/perf/StateOccupancy.java "$root/$core/client/perf/FrameEvents.java" \
    tools/perf/state-memory/CheckOccupancy.java tools/perf/layouts/*.java
settings="$root/tools/perf/play.jfc"
cd "$out"
opts=(-ea -Xmx160m -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC)
java "${opts[@]}" -cp "$out:$cp" ExportLayouts stack-*.json sodium.json access.json more.json
probe=com.cybersicilian.exile_core.client.perf.CheckOccupancy
java "${opts[@]}" -cp "$out:$cp" "$probe" "$settings" false
java "${opts[@]}" -Dexilecraft.diagnostic.stateOccupancy=true -cp "$out:$cp" "$probe" "$settings" true
cp Sizes.class ReadLayouts.class measure/
pkg=com/cybersicilian/exile_core/client/perf
mkdir -p "measure/$pkg"
cp "$pkg"/StateOccupancy*.class "measure/$pkg/"
cd measure
python3 -B - <<'PY'
import zipfile
with zipfile.ZipFile("probe.jar","w") as z:
    z.writestr("META-INF/MANIFEST.MF","Manifest-Version: 1.0\nPremain-Class: Sizes\n\n")
    z.write("Sizes.class")
PY
opts+=(-javaagent:probe.jar -cp .)
java "${opts[@]}" -XX:ObjectAlignmentInBytes=16 ReadLayouts unsupported
java "${opts[@]}" ReadLayouts 21 false
if [[ -n $jdk ]]; then
    "$jdk/bin/java" "${opts[@]}" -XX:-UseCompactObjectHeaders ReadLayouts 25 false
    "$jdk/bin/java" "${opts[@]}" -XX:+UseCompactObjectHeaders ReadLayouts 25 true
fi
