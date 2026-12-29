#!/usr/bin/env bash
# Java 21, pinned .7 client assets and the existing NeoForge moddev cache. No Minecraft launch.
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
cp="$tmp/sodium.jar:$cp"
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
python3 - "$tmp" <<'PY'
import json, sys
from pathlib import Path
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
for compact in true false; do
    (cd "$tmp"; java -Xmx160m -XX:ActiveProcessorCount=1 -ea -Dexilecraft.compact="$compact" -cp "$tmp:$cp" \
        com.cybersicilian.exile_tinkers.assembly.client.CheckNative "$game/mods" "$cache/neoformruntime/artifacts/minecraft_1.21.1_client.jar")
done
