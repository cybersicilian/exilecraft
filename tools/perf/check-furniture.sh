#!/usr/bin/env bash
# Offline Java 21. Transform and test Decocraft 3.0.11 without launching Minecraft.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
    "$game"/mods/{decocraft-3.0.11-*,exile_core}.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
# Use only these client mixins. The live plugin needs NeoForge discovery, unavailable here.
python3 - mods/exile-core/src/main/resources/exile_core.compat.mixins.json "$out" > "$out/decocraft.json" <<'PYTHON'
import json, sys
with open(sys.argv[1]) as source:
    config = json.load(source)
names = ["decocraft.CompactTextureSourceMixin", "decocraft.CompactFurnitureMixin", "decocraft.FurnitureIdentityMixin", "decocraft.FurnitureBakeMixin"]
for name in names:
    if config["client"].count(name) != 1:
        raise SystemExit("Expected client mixin " + name)
with open(sys.argv[2]+"/default-furniture.json", "w") as base:
    json.dump(dict(required=True, minVersion=config["minVersion"], package=config["package"],
                   compatibilityLevel=config["compatibilityLevel"], mixins=names[:2]), base)
json.dump(dict(required=True, minVersion=config["minVersion"], package=config["package"],
               compatibilityLevel=config["compatibilityLevel"], mixins=names), sys.stdout)
PYTHON
javac -J-Xmx165m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/client/{optional/DecoFaces,perf/DecoModelFields,perf/PackedQuads}.java \
    "$core"/mixin/compat/decocraft/*.java tools/perf/frames/OfflineMixin.java
# Only the texture atlas is simulated. Keep the stub out of the production compile and game.
cat > "$out/TextureAtlasSprite.java" <<'JAVA'
package net.minecraft.client.renderer.texture;
public final class TextureAtlasSprite {
    private final float u, v;
    public TextureAtlasSprite(int id) {
        u = (id & 63) / 64f;
        v = ((id >>> 6) & 63) / 64f;
    }
    public float getU(float f) { return u + f / 64; }
    public float getV(float f) { return v + f / 64; }
}
JAVA
javac -J-Xmx165m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$out:$cp" -d "$out" \
    "$out/TextureAtlasSprite.java" tools/perf/CheckFurniture.java
if [[ ${2:-} == --quads ]]; then
    cd "$out"
    jvm=(java -ea -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xmx140m -cp "$out/woven:$out:$cp")
    "${jvm[@]}" CheckFurniture weave
    "${jvm[@]}" -Dexilecraft.optimize.furnitureColumns=false CheckFurniture quads "$game"/mods/decocraft-3.0.11-*.jar
    "${jvm[@]}" CheckFurniture quads "$game"/mods/decocraft-3.0.11-*.jar
    exit 0
fi
javac -J-Xmx180m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$cp" \
    "$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    -d "$out/options" "$core"/mixin/compat/CompatMixinPlugin.java tools/perf/options/*.java
cd "$out"
java -XX:ActiveProcessorCount=1 -ea -Xmx192m -cp "$out/options:$cp" CheckOptimizationOptions
heap=640m
if [[ "${2:-}" == --bounded || "${2:-}" == --surfaces ]]; then heap=240m; fi
jvm=(java -ea -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -XX:MarkSweepAlwaysCompactCount=1 "-Xmx$heap" -cp "$out/woven:$out:$cp")
"${jvm[@]}" CheckFurniture weave
mv woven standard-hooks
"${jvm[@]}" CheckFurniture weave rotations
mv woven rotation-hooks
if [[ "$heap" == 240m ]]; then
    # Change one factor at a time. Reverse order between profiles.
    pairs=("false false false false" "true false false false" "true true true true")
    if [[ $2 == --surfaces ]]; then
        pairs=("true false false false" "true true false false" "true true true false" "true false true false")
    fi
    reference=
    for compact in true false; do
        for ((i=0;i<${#pairs[@]};i++)); do
            k=$i
            if [[ $compact == false ]]; then k=$((${#pairs[@]}-1-i)); fi
            read -r pages columns rotations index <<< "${pairs[k]}"
            hooks=standard-hooks
            if [[ $rotations == true ]]; then hooks=rotation-hooks; fi
            mv "$hooks" woven
            label="$compact-$pages-$columns-$rotations-$index"
            echo "compact=$compact pages=$pages columns=$columns rotations=$rotations index=$index"
            # Use absent JVM properties for the two Auto settings.
            if [[ $2 == --surfaces && $rotations == true && $columns == true ]]; then
                "${jvm[@]}" -Dexilecraft.compact="$compact" CheckFurniture "$game"/mods/decocraft-3.0.11-*.jar true bounded | tee "$label.log"
            else
                "${jvm[@]}" -Dexilecraft.compact="$compact" -Dexilecraft.optimize.decocraftFaces=true \
                    -Dexilecraft.optimize.decocraftQuads=true -Dexilecraft.optimize.furnitureColumns="$columns" \
                    -Dexilecraft.optimize.furniturePages="$pages" -Dexilecraft.optimize.furnitureIndex="$index" \
                    CheckFurniture "$game"/mods/decocraft-3.0.11-*.jar true bounded | tee "$label.log"
            fi
            sed -n '/^rotations=/p; s/^index=.* metadata=/metadata=/p; /^sha256=/p' "$label.log" > "$label.sum"
            test "$(wc -l < "$label.sum")" -eq 3
            if [[ -z "$reference" ]]; then reference="$label.sum"; fi
            cmp "$reference" "$label.sum"
            mv woven "$hooks"
        done
    done
    exit 0
fi
for compact in false true; do
    mv standard-hooks woven
    for pair in "false false false false" "true false false false" "true true false false" "true true true false" "true true true true"; do
        read -r enabled columns index transforms <<< "$pair"
        if [[ "$transforms" == true ]]; then
            mv woven standard-hooks
            mv rotation-hooks woven
        fi
        label="$compact-$enabled-$columns-$index-$transforms"
        "${jvm[@]}" -Dexilecraft.compact="$compact" -Dexilecraft.optimize.decocraftFaces="$enabled" \
            -Dexilecraft.optimize.decocraftQuads="$enabled" -Dexilecraft.optimize.furnitureColumns="$columns" \
            -Dexilecraft.optimize.furnitureIndex="$index" \
            CheckFurniture "$game"/mods/decocraft-3.0.11-*.jar "$enabled" | tee "$label.log"
        sed -n '/^rotations=/p; s/^index=.* metadata=/metadata=/p; /^sha256=/p' "$label.log" > "$label.sum"
        test "$(wc -l < "$label.sum")" -eq 3
        cmp false-false-false-false-false.sum "$label.sum"
    done
    mv woven rotation-hooks
done
