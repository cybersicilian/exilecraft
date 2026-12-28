#!/usr/bin/env bash
# Compile the shared client changes against a staged game. No Minecraft or GL context.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$PWD/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar "$deps"/org.lwjgl/lwjgl*/3.3.3/*/*.jar \
    "$deps"/org.jetbrains/annotations/24.1.0/*/annotations-24.1.0.jar "$game"/mods/{geckolib-*,exile_core}.jar "$PWD"/libs/exile-rules/build/libs/*.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 - mods/exile-core/src/main/resources/exile_core.mixins.json > "$out/shared.json" <<'PYTHON'
import json, sys
config = json.load(open(sys.argv[1]))
names = ["perf.CompactAtlasMixin", "perf.ReloadAtlasMixin"]
assert all(config["client"].count(name) == 1 for name in names)
json.dump(dict(required=True, minVersion=config["minVersion"], package=config["package"],
               compatibilityLevel=config["compatibilityLevel"], mixins=names), sys.stdout)
PYTHON
javac -J-Xmx384m -J-XX:ActiveProcessorCount=2 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/client/perf/{FrameStrips,ShelfStitcher,PerfProfiles,CompactSprites,StaticSprite,PanoramaCopies}.java \
    "$core"/mixin/perf/{CompactAtlasMixin,ReloadAtlasMixin}.java \
    "$core"/client/{motion/HiddenWhileSwinging,bloom/SeasonalFlowers}.java \
    "$core"/recipes/{RecipeBook,Catalogue}.java "$core"/scene/client/{SceneClient,FreezeFrame}.java \
    "$core"/ui/client/SketchFrame.java "$core"/ledger/client/{HomeLevels,RoomSketch,LedgerClient,RecipeKeys,AdvancementRecipes,LedgerScreen}.java \
    libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/perf/*.java \
    tools/perf/{frames/OfflineMixin,InstalledAssets,CheckSharedClient}.java
cd "$out"
for compact in false true; do
    echo "exilecraft.compact=$compact"
    java -ea -Xmx256m -XX:ActiveProcessorCount=2 -Dexilecraft.compact="$compact" -Dexilecraft.optimize.mips=false \
        -cp "$out:$cp" CheckSharedClient "$game/mods"
done
