#!/usr/bin/env bash
# Offline Java 21 replay. Does not launch Minecraft or modify the supplied game.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "${1:?Pass the managed .minecraft directory}" && pwd)
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
root="${EXILE_OFFLINE_SOURCE:-$PWD}"
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$game"/mods/moonlight-1.21.1-3.8.5-neoforge.jar "$root/mods/exile-core/dist/exile_core.jar" "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services" "$out/woven"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 -B - "$out/world.json" <<'PYTHON'
import json, pathlib, sys
config = json.loads(pathlib.Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
subset = {k: config[k] for k in ("required", "package", "minVersion", "compatibilityLevel")}
subset["mixins"] = ["neoforge." + n + "Mixin" for n in ("TemplatePosition", "LocalDistance", "RecipeText", "IngredientCheck")]
subset["mixins"].append("moonlight.SwapInputMixin")
for hook in subset["mixins"]:
    assert config["client"].count(hook) == 1 and hook not in config["mixins"]
pathlib.Path(sys.argv[1]).write_text(json.dumps(subset))
PYTHON
javac -J-Xmx192m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/mixin/compat/moonlight/SwapInputMixin.java "$core"/mixin/compat/neoforge/{IngredientCheck,TemplatePosition,RecipeText,LocalDistance}Mixin.java \
    "$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java \
    "$core"/budget/{TemplatePositions,RecipeText,SwapInput}.java "$core"/mixin/compat/CompatMixinPlugin.java \
    "$root"/tools/perf/{frames/OfflineMixin,InstalledAssets}.java tools/perf/{CheckIngredients,CheckWorldHeap}.java
launcher=()
for file in "$root"/launcher/src/*.java; do
    if [[ ${file##*/} != Optimization.java ]]; then launcher+=("$file"); fi
done
javac -J-Xmx192m -J-XX:ActiveProcessorCount=1 --release 21 -proc:none -sourcepath '' -cp "$cp" -d "$out/controls" \
    "${launcher[@]}" launcher/src/Optimization.java tools/perf/CheckWorldControls.java "$root/$core/ui/client/dusk/Dusk.java" "$root/$core/client/perf/PlayRequest.java" \
    "$root/mods/exile-earlywindow/src/main/java/com/cybersicilian/exile_earlywindow/GameStart.java"
cd "$out"
jvm=(java -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx160m -ea)
"${jvm[@]}" -cp "$out:$cp" CheckWorldHeap weave
"${jvm[@]}" -cp "$out:$cp" CheckWorldHeap positions "$game/mods"
"${jvm[@]}" -cp "$out:$cp" CheckWorldHeap stock "$game/mods"
"${jvm[@]}" -cp "$out/woven:$out:$cp" CheckWorldHeap shared "$game/mods"
"${jvm[@]}" -cp "$out/controls:$cp" exile.CheckWorldControls
