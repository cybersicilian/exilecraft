#!/usr/bin/env bash
# Java 21, installed client and cached NeoForge dependencies. No game or Gradle process.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
root=${2:-$PWD}
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$game"/mods/{fairylights-8.0.16-neoforge-1.21.1,SereneSeasons-neoforge-1.21.1-10.1.0.9,fancymenu_neoforge_3.11.0_MC_1.21.1,accessories-neoforge-1.1.0-beta.54+1.21.1,accessories_compat_layer-neoforge-0.1.13+1.21.1}.jar; do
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
out = Path(sys.argv[1])
config = json.loads(Path('mods/exile-core/src/main/resources/exile_core.compat.mixins.json').read_text())
names = ['accessories.SlotNameMixin', 'accessories_compat_layer.SlotOrderMixin',
         'fairylights.FastenerScanMixin',
         'sereneseasons.DimensionNameMixin','fancymenu.ScopeProbeMixin']
for name in names:
    assert config['client'].count(name)==1 and name not in config['mixins']
data = dict(required=True,minVersion=config['minVersion'],package=config['package'],
            compatibilityLevel=config['compatibilityLevel'],mixins=names)
(out/'scans.json').write_text(json.dumps(data))

PY
cp="$cp:$root/mods/exile-core/build/classes/java/main"
javac -J-XX:TieredStopAtLevel=1 -J-Xmx512m -J-XX:ActiveProcessorCount=2 -proc:none -sourcepath '' --release 21 -cp "$cp" -d "$out" \
    "$core"/client/perf/SortedIterator.java "$core"/mixin/compat/{accessories/SlotName,accessories_compat_layer/SlotOrder}Mixin.java \
    "$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/survey/Survey.java "$core"/mixin/compat/CompatMixinPlugin.java \
    "$core"/mixin/compat/{sereneseasons/DimensionName,fairylights/FastenerScan,fancymenu/ScopeProbe}Mixin.java \
    "$root"/tools/perf/frames/OfflineMixin.java tools/perf/CheckModScans.java
javac -J-XX:TieredStopAtLevel=1 -J-Xmx256m -J-XX:ActiveProcessorCount=2 -proc:none --release 21 -sourcepath '' -cp "$out:$cp" -d "$out/options" \
    "$root"/tools/perf/options/{LoadingModList,ModFileInfo}.java tools/perf/options/CheckOptimizationOptions.java
java -Xmx256m -XX:ActiveProcessorCount=2 -ea -cp "$out/options:$out:$cp" CheckOptimizationOptions
mkdir "$out/fixtures"
python3 tools/perf/scan_fixtures.py "$out/fixtures" "$core/survey/Survey.java"
javac -J-XX:TieredStopAtLevel=1 -J-Xmx384m -J-XX:ActiveProcessorCount=2 -proc:none --release 21 -cp "$cp:$out" -d "$out/fixtures" \
    "$out"/fixtures/*.java tools/perf/ReplayModScans.java
cd "$out"
java -Xmx512m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -ea -cp "$out:$cp" CheckModScans
for trial in "false original" "false patched" "true patched" "true original"; do
    read -r compact mode <<< "$trial"
    echo "compact=$compact"
    java -ea -Dexilecraft.compact="$compact" -Xmx384m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -cp "$out/$mode:$out/fixtures:$out:$cp" ReplayModScans "$mode"
    if [[ -f patched.results ]]; then cmp original.results patched.results; fi
done
