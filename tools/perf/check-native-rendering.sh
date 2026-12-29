#!/usr/bin/env bash
# Java 21, pinned .8 client assets and the existing NeoForge moddev cache. No Minecraft launch.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
tinkers=mods/exile-tinkers/src/main/java/com/cybersicilian/exile_tinkers
dev="$PWD/mods/exile-core/build/moddev"
cache="${GRADLE_USER_HOME:-$HOME/.gradle}/caches"
deps="$cache/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar \
    "$game"/mods/{NeoTinkers-*,NeoMantle-*,exile_core}.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
unzip -p "$game"/mods/sodium-neoforge-0.8.13+mc1.21.1.jar 'META-INF/jarjar/*-mod.jar' > "$tmp/sodium.jar"
modernfix="$game/mods/modernfix-neoforge-5.28.0+mc1.21.1.jar"
cp="$modernfix:$tmp/sodium.jar:$cp"
javac -J-Xmx240m -J-XX:ActiveProcessorCount=1 --release 21 -proc:none -sourcepath '' -cp "$cp" -d "$tmp" \
    "$core"/client/perf/{PanoramaCopies,PerfProfiles,CompactSprites,StaticSprite}.java \
    "$core"/mixin/perf/{CompactAtlasMixin,SodiumScratchMixin}.java \
    "$tinkers"/assembly/client/{InlayAtlas,WornInlay}.java \
    "$tinkers"/mixin/client/{InlayAtlasMixin,InlayTextureMixin}.java \
    libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/perf/*.java tools/perf/{InstalledAssets,CheckNative,frames/OfflineMixin,WeaveNative}.java
# Check real registrations before loading only these client mixins in the offline service.
mkdir -p "$tmp/META-INF/services"
echo OfflineMixin > "$tmp/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$tmp/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - "$tmp" "$modernfix" <<'PY'
import json, sys, zipfile
from pathlib import Path
out = Path(sys.argv[1])
with zipfile.ZipFile(sys.argv[2]) as archive:
    access = archive.read("META-INF/accesstransformer.cfg").decode().splitlines()
    if "public net.minecraft.client.renderer.texture.Stitcher$Holder" not in access:
        raise SystemExit("Missing ModernFix stitcher access")
with zipfile.ZipFile(out / "sodium.jar") as archive:
    data = json.loads(archive.read("sodium-common.mixins.json"))
hooks = ["features.textures.NativeImageAccessor", "features.textures.mipmaps.SpriteContentsMixin",
         "features.textures.mipmaps.MipmapGeneratorMixin"]
for hook in hooks:
    if hook not in data["client"]:
        raise SystemExit(f"Missing Sodium hook {hook}")
(out / "native-sodium.json").write_text(json.dumps(dict(package=data["package"], mixins=hooks,
    required=True, minVersion="0.8", compatibilityLevel="JAVA_21")))
for mod, names in {
    "core": ["perf.CompactAtlasMixin", "perf.SodiumScratchMixin"],
    "tinkers": ["client.InlayAtlasMixin", "client.InlayTextureMixin"],
}.items():
    src = Path(f"mods/exile-{mod}/src/main/resources/exile_{mod}.mixins.json")
    config = json.loads(src.read_text())
    for name in names:
        if config["client"].count(name) != 1 or name in config["mixins"]:
            raise SystemExit(f"Expected one client registration of {name} in {src}")
    subset = {k: config[k] for k in ["package", "minVersion", "compatibilityLevel", "required"]}
    Path(sys.argv[1], f"native-{mod}.json").write_text(json.dumps(dict(subset, mixins=names)))
PY
(cd "$tmp"; java -Xmx320m -XX:ActiveProcessorCount=1 -ea -cp "$tmp:$cp" WeaveNative)
# Separate JVMs prevent the vanilla replay from resolving any transformed classes.
for mode in patched vanilla; do
    for compact in true false; do
        (cd "$tmp"; java -Xmx160m -XX:ActiveProcessorCount=1 -ea -Dexilecraft.compact="$compact" -cp "$tmp/$mode:$tmp:$cp" \
            com.cybersicilian.exile_tinkers.assembly.client.CheckNative "$game/mods" "$cache/neoformruntime/artifacts/minecraft_1.21.1_client.jar" "$mode")
    done
done
