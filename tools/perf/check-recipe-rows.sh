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
jei="$game/mods/jei-1.21.1-neoforge-19.76.1.484.jar"
for jar in "$jei" "$root/mods/exile-core/dist/exile_core.jar" "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
    "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services" "$out/woven"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
python3 -B - "$out/rows.json" <<'PYTHON'
import json, pathlib, sys
config = json.loads(pathlib.Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
subset = {k: config[k] for k in ("required", "package", "minVersion", "compatibilityLevel")}
subset["mixins"] = ["jei.IngredientRowsMixin", "jei.RecipeGroupsMixin", "jei.RecipeListsMixin"]
for hook in subset["mixins"]:
    assert config["client"].count(hook) == 1 and hook not in config["mixins"]
pathlib.Path(sys.argv[1]).write_text(json.dumps(subset))
PYTHON
javac -J-Xmx164m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none --release 21 -sourcepath '' -cp "$cp" -d "$out" \
    "$core"/client/perf/RecipeRows.java "$core"/mixin/compat/jei/{IngredientRows,RecipeGroups,RecipeLists}Mixin.java \
    "$root/$core"/compat/{DeferredScreens,RegistrySuppliers,StateTraitLayout,StateViews}.java "$core"/mixin/compat/CompatMixinPlugin.java \
    "$root"/tools/perf/options/{LoadingModList,ModFileInfo}.java "$root/tools/perf/frames/OfflineMixin.java" tools/perf/CheckRecipeRows.java
python3 -B tools/perf/recipe_rows.py "$game/mods" > "$out/rows.tsv"
cd "$out"
jvm=(java -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:MarkSweepAlwaysCompactCount=1 -Xmx176m -ea)
"${jvm[@]}" -cp "$out:$cp" CheckRecipeRows weave
for compact in false true; do
    for mode in stock woven; do
        "${jvm[@]}" -Dexilecraft.compact="$compact" -cp "$out/$mode:$out:$cp" CheckRecipeRows "$mode" | tee "$compact-$mode.log"
    done
done

python3 -B - <<'PYTHON'
import pathlib, re
for compact in ("false", "true"):
    def read(mode):
        log = pathlib.Path(f"{compact}-{mode}.log").read_text()
        return tuple(map(int, re.search(r"files=(\d+) ids=(\d+) allocated=(\d+) retained=(\d+)", log).groups()))
    stock, woven = read("stock"), read("woven")
    assert stock[:2] == woven[:2] and woven[2] < stock[2] and woven[3] < stock[3], (stock, woven)
    print(f"PASS compact={compact} allocated -{(stock[2]-woven[2])/2**20:.2f} MiB, retained -{(stock[3]-woven[3])/2**20:.2f} MiB")
PYTHON
