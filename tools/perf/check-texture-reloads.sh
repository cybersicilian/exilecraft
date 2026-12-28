#!/usr/bin/env bash
# Offline Java 21. Keep the two GPU stand-ins in this temporary test runtime only.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass a managed instance .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
front=mods/exile-frontier/src/main/java/com/cybersicilian/exile_frontier/client
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$deps"/org.jetbrains/annotations/24.1.0/*/annotations-24.1.0.jar "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar \
    "$game"/mods/{geckolib-*,modonomicon-*,exile_core,exile_frontier}.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - mods/exile-core/src/main/resources/exile_core.mixins.json > "$out/layers.json" <<'PYTHON'
import json, sys
with open(sys.argv[1]) as source:
    config = json.load(source)
names = ["perf.GuideLayerMixin", "ui.StaticLogoMixin"]
for name in names:
    if config["client"].count(name) != 1:
        raise SystemExit("Expected client mixin " + name)
json.dump(dict(required=True, minVersion=config["minVersion"], package=config["package"],
               compatibilityLevel=config["compatibilityLevel"], mixins=names), sys.stdout)
PYTHON
# Compile production code and tests against the real client classes.
javac -J-XX:ActiveProcessorCount=2 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/ui/client/InstalledLabel.java "$core"/mixin/ui/StaticLogoMixin.java \
    libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/perf/*.java \
    "$core"/client/perf/CompactPacing.java "$core"/client/perf/{GeneratedTexture,PerfProfiles}.java \
    "$core"/client/perf/LayerCache.java tools/perf/CheckLayerCache.java \
    "$core"/client/perf/GuideLayers.java "$core"/mixin/perf/GuideLayerMixin.java "$front"/CrackSteps.java \
    tools/perf/frames/OfflineMixin.java tools/perf/reloads/*.java
# MissingTextureAtlasSprite asks the absent game singleton for its texture manager.
cat > "$out/MissingTextureAtlasSprite.java" <<'JAVA'
package net.minecraft.client.renderer.texture;
public final class MissingTextureAtlasSprite {
    public static DynamicTexture getTexture() { return null; }
}
JAVA
if [[ ${2:-} == --gl ]]; then
    javac -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" "$out/MissingTextureAtlasSprite.java"
    args=(-ea -XX:ActiveProcessorCount=2 -Xmx512m -cp "$out:$cp")
    if [[ $(uname -s) == Darwin ]]; then args+=(-XstartOnFirstThread); fi
    cd "$out"
    for compact in false true; do
        java "${args[@]}" -Dexilecraft.compact="$compact" \
            com.cybersicilian.exile_frontier.client.CheckDamageGL "$game"/mods/exile_frontier.jar
    done
    exit 0
fi
# Without a GL context retain the canvas for pixel comparisons.
cat > "$out/DynamicTexture.java" <<'JAVA'
package net.minecraft.client.renderer.texture;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.server.packs.resources.ResourceManager;
public class DynamicTexture extends AbstractTexture {
    private NativeImage pixels;
    public DynamicTexture(NativeImage image) { pixels = image; }
    public NativeImage getPixels() { return pixels; }
    public void load(ResourceManager resources) {}
    public void releaseId() {}
    public void close() {
        if (pixels == null) throw new AssertionError("Double close");
        pixels.close();
        pixels = null;
    }
}
JAVA
javac -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" "$out"/{DynamicTexture,MissingTextureAtlasSprite}.java
cd "$out"
java -ea -XX:ActiveProcessorCount=2 -Xmx512m -cp "$out:$cp" CheckLayerCache
for compact in false true; do
    java -ea -XX:ActiveProcessorCount=2 -Xmx512m -Dexilecraft.compact="$compact" -Dexilecraft.optimize.uploadOnly=false -cp "$out:$cp" \
        CheckTextureReloads "$game"/mods/neovitae-*.jar "$game"/mods/exile_frontier.jar
done
java -ea -XX:ActiveProcessorCount=2 -Xmx512m -Dexilecraft.optimize.damageSheets=false \
    -Dexilecraft.optimize.guideLayers=false -cp "$out:$cp" \
    CheckTextureReloads "$game"/mods/neovitae-*.jar "$game"/mods/exile_frontier.jar
