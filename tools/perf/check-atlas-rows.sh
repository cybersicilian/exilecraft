#!/usr/bin/env bash
# Java 21 with populated ModDev caches and a locally installed .minecraft directory.
set -euo pipefail
game=$(cd "${1:?pass the installed .minecraft directory}" && pwd)
repo=$(cd "$(dirname "$0")/../.." && pwd)
cd "$repo"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$repo/mods/exile-core/build/moddev"
cache="${GRADLE_USER_HOME:-$HOME/.gradle}/caches"
deps="$cache/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar \
    "$game"/mods/{guideme-*,appliedenergistics2-*,exile_core}.jar; do
    [[ -f "$jar" ]] || { echo "Missing $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
unzip -p "$game"/mods/sodium-neoforge-*.jar 'META-INF/jarjar/fabric-renderer-api-v1*.jar' > "$out/finder.jar"
unzip -p "$game"/mods/sodium-neoforge-*.jar 'META-INF/jarjar/*-mod.jar' > "$out/sodium.jar"
cp="$out:$out/finder.jar:$out/sodium.jar:$cp"
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - mods/exile-core/src/main/resources/exile_core.mixins.json "$out/sodium.jar" > "$out/rows.json" <<'PY'
import json, sys, zipfile
# Reject shader changes that would invalidate TerrainUV's CPU decode.
with zipfile.ZipFile(sys.argv[2]) as sodium:
    def shader(path):
        return " ".join(sodium.read("assets/sodium/shaders/" + path).decode().split())
    vertex = shader("include/chunk_vertex.glsl")
    assert "const uint TEXTURE_BITS = 15u;" in vertex
    assert "return vec2(a_TexCoord & TEXTURE_MAX_VALUE) / float(TEXTURE_MAX_COORD);" in vertex
    assert "return mix(vec2(-1.0), vec2(1.0), bvec2(a_TexCoord >> TEXTURE_BITS));" in vertex
    assert "v_TexCoord = (_vert_tex_diffuse_coord_bias * u_TexCoordShrink) + _vert_tex_diffuse_coord;" in shader(
        "blocks/block_layer_opaque.vsh")
with open(sys.argv[1]) as source:
    config = json.load(source)
names = ["perf.AtlasRowsMixin", "perf.FinderRowsMixin", "perf.FinderNodeRowsMixin"]
for name in names:
    if config["client"].count(name) != 1 or name in config["mixins"]:
        raise SystemExit("Expected client mixin " + name)
with open(sys.argv[1].replace(".mixins.", ".compat.mixins.")) as source:
    compat = json.load(source)
bias = "sodium.AtlasBiasMixin"
assert compat["package"] == config["package"] + ".compat"
assert compat["client"].count(bias) == 1 and bias not in compat["mixins"]
names.append("compat." + bias)
json.dump(dict(required=True, minVersion=config["minVersion"], package=config["package"],
               compatibilityLevel=config["compatibilityLevel"], mixins=names), sys.stdout)
PY
compiler=(javac -J-Xmx384m -J-XX:ActiveProcessorCount=2 -proc:none --release 21 -sourcepath '')
"${compiler[@]}" -cp "$cp" -d "$out" \
    "$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/mixin/compat/{CompatMixinPlugin,sodium/AtlasBiasMixin}.java \
    "$core"/mixin/perf/{AtlasRows,FinderRows,FinderNodeRows}Mixin.java \
    "$core"/client/perf/{AtlasRows,PanoramaCopies,PerfProfiles,CompactSprites,StaticSprite}.java \
    libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/perf/*.java \
    tools/perf/InstalledAssets.java tools/perf/frames/OfflineMixin.java
"${compiler[@]}" -cp "$cp" -d "$out" tools/perf/options/{LoadingModList,ModFileInfo,CheckOptimizationOptions}.java \
    tools/perf/rows/*.java
cd "$out"
opts=(-ea -XX:ActiveProcessorCount=2 -XX:+UseSerialGC)
pkg=com.cybersicilian.exile_core.client.perf
java "${opts[@]}" -Xmx512m -cp "$cp" WeaveAtlasRows
java "${opts[@]}" -Xmx750m -cp "$cp" "$pkg.AtlasRowInputs" "$game" \
    "$repo/mods/exile-core/src/main/resources/assets/exile_core/perf/profiles.json" \
    "$cache/neoformruntime/artifacts/minecraft_1.21.1_client.jar"
shasum -a 256 sizes.txt
# Auto has no JVM property. Check that it retains the original height.
java "${opts[@]}" -Xmx256m -cp "woven:$cp" "$pkg.CheckAtlasRows"
for opt in false true; do
    java "${opts[@]}" -Xmx520m -Dexilecraft.optimize.atlasRows=$opt -cp "woven:$cp" \
        "$pkg.CheckAtlasRows" sizes.txt | tee "$opt.log"
    grep ' hits=' "$opt.log" > "$opt.nodes"
done
diff -u false.nodes true.nodes
