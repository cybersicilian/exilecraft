#!/usr/bin/env bash
# Java 21 offline replay. Transform only the relevant mixins from the pinned client.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
ferrite="$game/mods/ferritecore-7.0.3-neoforge.jar"
modern="$game/mods/modernfix-neoforge-5.28.0+mc1.21.1.jar"
copycats="$game/mods/copycats-3.0.11+mc.1.21.1-neoforge.jar"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$ferrite" "$modern" "$copycats"; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services" "$out/woven"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - "$out" "$ferrite" "$modern" "$copycats" <<'PYTHON'
import json, pathlib, sys, zipfile
def read(index, name):
    with zipfile.ZipFile(sys.argv[index]) as jar:
        return json.loads(jar.read(name + ".json"))
def emit(name, config, hooks, side="mixins"):
    for hook in hooks:
        if config[side].count(hook) != 1 or side == "client" and hook in config["mixins"]:
            raise SystemExit("Missing or misplaced hook " + hook)
    subset = {k: config[k] for k in ("required", "package", "minVersion")}
    subset.update(mixins=hooks, compatibilityLevel="JAVA_21")
    (pathlib.Path(sys.argv[1]) / (name + ".json")).write_text(json.dumps(subset))
emit("ferrite", read(2, "ferritecore.blockstatecache.mixin"), ["BlockStateBaseMixin", "BlockStateCacheMixin"])
emit("access", read(2, "ferritecore.accessors.mixin"),
     ["VoxelShapeAccess", "ArrayVSAccess", "DiscreteVSAccess", "BitSetDVSAccess"])
emit("modern", read(3, "modernfix-modernfix.mixins"), ["perf.reduce_blockstate_cache_rebuilds.BlockStateBaseMixin",
     "perf.cache_blockstate_cache_arrays.AbstractBlockStateCacheMixin"])
emit("copycats", read(4, "copycats-common.mixins"), ["foundation.copycat.BlockStateBaseCacheMixin"])
config = pathlib.Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json")
emit("share", json.loads(config.read_text()), ["ferritecore.ShapeRowMixin", "ferritecore.ShapeCacheMixin"], "client")
PYTHON
javac -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/mixin/compat/ferritecore/{ShapeRowMixin,ShapeCacheMixin}.java "$core"/client/perf/ShapeCaches.java \
    tools/perf/frames/OfflineMixin.java tools/perf/CheckShapeCaches.java
cd "$out/woven"
java -Xmx160m -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -ea -cp "$out:$cp" CheckShapeCaches accessors
for mode in stock shared extra; do
    echo "$mode"
    java -Xbatch -Xmx192m -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -XX:MarkSweepAlwaysCompactCount=1 \
        -ea -cp "$PWD:$out:$cp" CheckShapeCaches "$mode" 125074
done
