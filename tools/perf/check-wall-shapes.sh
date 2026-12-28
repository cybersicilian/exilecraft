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
    "$li" "$game/mods/modernfix-neoforge-5.28.0+mc1.21.1.jar" "$game/mods/ferritecore-7.0.3-neoforge.jar"; do
    [[ -f "$jar" ]] || { echo "Missing $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
fer="$game/mods/ferritecore-7.0.3-neoforge.jar"

out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out"/{input/META-INF/services,woven}
echo OfflineMixin > "$out/input/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/input/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - "$out" "$li" "$fer" <<'PY'
from pathlib import Path
import json, sys, zipfile
out=Path(sys.argv[1])
config=json.loads(Path('mods/exile-core/src/main/resources/exile_core.compat.mixins.json').read_text())
for file,hooks in [('input/wall.json',['neoforge.WallShapesMixin']),
                   ('input/grid.json',['neoforge.AxisMixin','neoforge.GridJoinMixin'])]:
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
with zipfile.ZipFile(sys.argv[3]) as jar:
    cfg=json.loads(jar.read('ferritecore.accessors.mixin.json'))
    hooks=['VoxelShapeAccess','ArrayVSAccess','DiscreteVSAccess','BitSetDVSAccess']
    assert set(hooks)<=set(cfg['mixins'])
    subset={k:cfg[k] for k in ('package','required','minVersion')}
    (out/'input/access.json').write_text(json.dumps(dict(subset,mixins=hooks,compatibilityLevel='JAVA_21')))
PY
jc=(javac -J-Xmx192m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '')
jvm=(java -Xmx192m -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xbatch -ea)

cat > "$out/input/modern.json" <<'JSON'
{"required":true,"minVersion":"0.8","package":"org.embeddedt.modernfix.common.mixin","compatibilityLevel":"JAVA_21","mixins":["perf.deduplicate_wall_shapes.WallBlockMixin"]}
JSON
"${jc[@]}" -cp "$cp" -d "$out/input" tools/perf/frames/OfflineMixin.java \
    "$core"/client/perf/{GridJoin,WallShapes}.java "$core"/mixin/compat/neoforge/{AxisMixin,GridJoinMixin,WallShapesMixin}.java \
    tools/perf/voxel/LithiumShapes.java tools/perf/walls/{WeaveWall,Fixture,WallProbe}.java
cd "$out"
for mode in off on; do
    "${jvm[@]}" -XX:TieredStopAtLevel=1 -cp "input:$cp" WeaveWall "$mode"
    "${jvm[@]}" -XX:TieredStopAtLevel=1 -XX:MarkSweepAlwaysCompactCount=1 -cp "woven:input:$cp" WallProbe "$mode" "${2:-48}"
    mv input/net "$mode-net"
done
cmp on.boxes off.boxes
shasum -a 256 *.boxes
echo 'PASS ordered map IDs and every box coordinate match'
