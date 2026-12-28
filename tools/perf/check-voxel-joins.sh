#!/usr/bin/env bash
# Offline Java 21 replay using the installed client jars and ModDev classes.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
li="$game/mods/lithium-neoforge-0.15.4+mc1.21.1.jar"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "${GRADLE_USER_HOME:-$HOME/.gradle}"/caches/modules-2/files-2.1/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$li" "$game/mods/voltaic-1.21.1-1.2.2.jar" "$game/mods/electrodynamics-1.21.1-1.1.1.jar" \
    "$game/mods/nuclearscience-1.21.1-0.9.4.jar"; do
    [[ -f "$jar" ]] || { echo "Missing $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out"/{input/META-INF/services,gridclasses,testout}
echo OfflineMixin > "$out/input/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/input/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - "$out" "$li" <<'PY'
from pathlib import Path
import json, sys, zipfile
out=Path(sys.argv[1])
config=json.loads(Path('mods/exile-core/src/main/resources/exile_core.compat.mixins.json').read_text())
for file,hooks in [('input/chair.json',['macaw.ChairRotationsMixin']),
                   ('input/turns.json',['voltaic.VoltaicTurnsMixin']),
                   ('gridclasses/grid.json',['neoforge.AxisMixin','neoforge.GridJoinMixin'])]:
    for h in hooks:
        if config['client'].count(h)!=1 or h in config['mixins']: raise SystemExit('Missing or misplaced '+h)
    subset={k:config[k] for k in ('package','minVersion','required','compatibilityLevel')}
    (out/file).write_text(json.dumps(dict(subset,mixins=hooks)))
with zipfile.ZipFile(sys.argv[2]) as jar:
    cfg=json.loads(jar.read('lithium.mixins.json'))
    chosen=[h for h in cfg['mixins'] if h.startswith(('shapes.specialized_shapes.', 'shapes.shape_merging.',
                                                     'shapes.optimized_matching.', 'shapes.precompute_shape_arrays.'))]
    if len(chosen)!=6: raise SystemExit('Unexpected Lithium shape mixins')
    subset={k:cfg[k] for k in ('package','required','compatibilityLevel','injectors')}
    (out/'input/lithium-shapes.json').write_text(json.dumps(dict(subset,mixins=chosen)))
PY
jc=(javac -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '')
jvm=(java -Xmx192m -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xbatch -ea)
tests="$PWD/tools/perf/voxel"
"${jc[@]}" -cp "$cp" -d "$out/input" tools/perf/frames/OfflineMixin.java \
    "$core"/mixin/compat/voltaic/VoltaicTurnsMixin.java "$core"/client/perf/QuarterTurn.java \
    "$tests"/{LithiumShapes,WeaveTurns,TurnCheck,QuarterCheck,AxisCheck}.java
"${jc[@]}" -cp "$out/input:$cp" -d "$out/gridclasses" "$core"/client/perf/GridJoin.java \
    "$core"/mixin/compat/neoforge/{AxisMixin,GridJoinMixin}.java "$tests"/WeaveGrid.java
furniture="$game/mods/mcw-furniture-3.4.1-mc1.21.1neoforge.jar"
[[ -f "$furniture" ]] || { echo "Missing $furniture" >&2; exit 1; }
"${jc[@]}" -cp "$out/input:$cp" -d "$out/input" "$core"/client/perf/ChairRotations.java \
    "$core"/mixin/compat/macaw/ChairRotationsMixin.java "$tests"/chairs/*.java
cd "$out"
base="input:$cp"
grid="gridwoven:gridclasses:$base"
"${jvm[@]}" -XX:TieredStopAtLevel=1 -cp "$base" WeaveTurns
"${jvm[@]}" -XX:TieredStopAtLevel=1 -cp "gridclasses:$base" WeaveGrid
"${jvm[@]}" -XX:TieredStopAtLevel=1 -cp "$grid:$furniture" WeaveChairs
for mode in off on; do "${jvm[@]}" -cp "$mode:$grid:$furniture" Probe "$mode"; done
cmp off.trace on.trace
echo 'PASS matching chair writes, coordinate bits and ordered collision boxes'
if [[ "${2:-}" == --chairs-only ]]; then exit 0; fi
"${jc[@]}" -cp "testout:$grid" -d testout "$tests"/{GridCheck,GridCost}.java
"${jvm[@]}" -cp "testout:$grid" net.minecraft.world.phys.shapes.GridCheck
"${jvm[@]}" -cp "testout:$grid" net.minecraft.world.phys.shapes.GridCost
"${jvm[@]}" -cp "$base" TurnCheck stock
"${jvm[@]}" -cp "woven:$base" TurnCheck turns
"${jvm[@]}" -cp "$grid" TurnCheck grid
"${jvm[@]}" -cp "woven:$grid" TurnCheck combined
for mode in turns grid combined; do cmp stock.boxes "$mode.boxes"; done
echo 'PASS all four ordered shape captures match'
"${jvm[@]}" -cp "woven:$grid" QuarterCheck
