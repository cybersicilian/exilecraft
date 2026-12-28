#!/usr/bin/env bash
# Offline only. Java 21, same cached dependencies as check-native-rendering.sh.
set -euo pipefail
cd "$(dirname "$0")/../.."
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
root="${EXILE_OFFLINE_SOURCE:-$PWD}"
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar \
    "$deps"/maven.modrinth/curios/9.6.1+1.21.1/*/*.jar "$root/mods/exile-core/build/create-ponder/ponder-neoforge.jar" \
    "$root/mods/exile-core/build/sodium-api/sodium-neoforge-mod.jar" "$root/mods/exile-core/dist/exile_core.jar"; do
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
names=["sodium.RegionBudgetMixin","neoforge.StreamLongSoundsMixin"]
assert all(config["client"].count(n)==1 and n not in config["mixins"] for n in names)
subset={k:config[k] for k in ["package","minVersion","compatibilityLevel","required"]}
Path(sys.argv[1],"pressure.json").write_text(json.dumps(dict(subset,mixins=names)))
PY
javac -J-Xmx220m -J-XX:ActiveProcessorCount=1 --release 21 -proc:none -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/client/perf/{MenuMemory,CavePostChain,TargetBindings,LongSounds}.java "$root/$core"/client/perf/{MenuHeap,PerfProfiles}.java \
    "$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/mixin/compat/{CompatMixinPlugin,sodium/RegionBudgetMixin,neoforge/StreamLongSoundsMixin}.java \
    "$root"/tools/perf/{InstalledAssets,frames/OfflineMixin}.java tools/perf/pressure/CheckPressure.java
javac -J-Xmx192m -J-XX:ActiveProcessorCount=1 --release 21 -proc:none -sourcepath '' -cp "$root/mods/exile-core/build/sodium-api/sodium-neoforge-mod.jar" -d "$out/mock" \
    tools/perf/pressure/{GlBuffer,NativeBuffer,CheckRegion}.java
javac -J-Xmx192m -J-XX:ActiveProcessorCount=1 --release 21 -proc:none -sourcepath '' -cp "$out:$cp" -d "$out/cave" \
    "$root"/tools/perf/caves/{Window,Minecraft}.java tools/perf/pressure/cave/*.java
launcher=()
for file in "$root"/launcher/src/*.java; do
    if [[ ${file##*/} != Optimization.java ]]; then launcher+=("$file"); fi
done
javac -J-Xmx192m -J-XX:ActiveProcessorCount=1 --release 21 -proc:none -sourcepath '' -cp "$cp" -d "$out/controls" \
    "${launcher[@]}" launcher/src/Optimization.java tools/perf/pressure/CheckControls.java "$root/$core/ui/client/dusk/Dusk.java" "$root/$core/client/perf/PlayRequest.java" \
    "$root/mods/exile-earlywindow/src/main/java/com/cybersicilian/exile_earlywindow/GameStart.java"
cd "$out"
run=(java -Xmx200m -XX:ActiveProcessorCount=1 -ea)
"${run[@]}" -cp "$out:$cp" CheckPressure
for compact in true false; do
    "${run[@]}" -Dexilecraft.compact="$compact" -cp "$out/mock:$out:$cp" CheckRegion
done
"${run[@]}" -cp "$out/cave:$out:$cp" com.cybersicilian.exile_core.client.perf.CheckMenuCaves
"${run[@]}" -cp "$out/controls:$cp" exile.CheckControls
