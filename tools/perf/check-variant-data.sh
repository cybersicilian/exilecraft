#!/usr/bin/env bash
# Offline Java 21. The second argument is the output of variants/scan.py.
set -euo pipefail
cd "$(dirname "$0")/../.."
game=$(cd "$1" && pwd)
inputs=$(cd "$2" && pwd)
root=${EXILE_OFFLINE_SOURCE:-$PWD}
python3 -B tools/perf/variants/identity.py "$root" "$game"
core=mods/exile-core/src/main/java/com/cybersicilian/exile_core
dev="$root/mods/exile-core/build/moddev"
deps="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
cp="$(paste -sd: "$dev/gameTestServerLegacyClasspath.txt")"
for jar in "$dev"/artifacts/*-merged.jar "$dev"/artifacts/neoforge-21.1.267.jar \
        "$deps"/io.github.llamalad7/mixinextras-neoforge/0.5.5/*/*.jar \
        "$game"/mods/{exile_core,modernfix-neoforge-5.28.0+mc1.21.1}.jar; do
    [[ -f "$jar" ]] || { echo "Missing dependency $jar" >&2; exit 1; }
    cp="$jar:$cp"
done
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
mkdir -p "$out/META-INF/services"
echo OfflineMixin > "$out/META-INF/services/org.spongepowered.asm.service.IMixinService"
echo 'OfflineMixin$Properties' > "$out/META-INF/services/org.spongepowered.asm.service.IGlobalPropertyService"
# The released client predates Teaching. A lookup must never evaluate a player's level.
cat > "$out/Teaching.java" <<'JAVA'
package com.cybersicilian.exile_core.skills;
import com.cybersicilian.exile.rules.Skill;
import net.minecraft.server.level.ServerPlayer;
public final class Teaching {
    public static int level(ServerPlayer student, Skill skill) { throw new AssertionError("unexpected player read"); }
}
JAVA
# The machine table reports loaded namespaces. Stand in for discovery only.
cat > "$out/ModList.java" <<'JAVA'
package net.neoforged.fml;
public final class ModList {
    public static ModList get() { return new ModList(); }
    public boolean isLoaded(String name) { return true; }
}
JAVA
# Supply the logger and mod ID without launching the game or registering content.
cat > "$out/ExileCore.java" <<'JAVA'
package com.cybersicilian.exile_core;
public final class ExileCore {
    public static final String MODID = "exile_core";
    public static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
}
JAVA
python3 -B - "$out" "$root" "$core" <<'PY'
import json, pathlib, subprocess, sys
out, repo, core = map(pathlib.Path, sys.argv[1:])
base = "e6de95877ae1680bff6ce7e0a892ff5a2016bd36"
def baseline(path):
    return subprocess.check_output(["git", "-C", repo, "show", f"{base}:{path}"]).decode()

patterns = baseline("libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/recipes/IdPatterns.java")
(out/"OldIdPatterns.java").write_text(patterns.replace("IdPatterns", "OldIdPatterns"))
classes = dict.fromkeys(("FurnitureTable", "FoodTable", "SkillXpTable", "ActXpTable"), "data")
classes.update(MachineXpTable="compat", RecipeSkills="crafting", SkyWorkings="crafting",
               FieldFinds="loot", PerkUses="skills", GenomeStrips="critters/vat")
for name, folder in classes.items():
    source = baseline(f"{core}/{folder}/{name}.java")
    (out/f"Old{name}.java").write_text(source.replace(name, "Old"+name).replace("IdPatterns", "OldIdPatterns"))
stock = "mods/exile-legends/src/main/java/com/cybersicilian/exile_legends/emporium/Oddments.java"
(out/"OldOddments.java").write_text(baseline(stock).replace("Oddments", "OldOddments").replace("IdPatterns", "OldIdPatterns"))
cfg = json.loads(pathlib.Path("mods/exile-core/src/main/resources/exile_core.mixins.json").read_bytes())
client = ["perf.FurnitureLeavesMixin", "perf.VariantListMixin"]
for name in client:
    assert cfg["client"].count(name) == 1 and name not in cfg["mixins"]
for filename, package, names in [
        ("resolver", "org.embeddedt.modernfix.common.mixin.perf.model_optimizations", ["MultiVariantMixin"]),
        ("variant-data", cfg["package"], client)]:
    (out/(filename+".json")).write_text(json.dumps(dict(required=True, package=package, mixins=names,
                                                       minVersion="0.8", compatibilityLevel="JAVA_21")))
PY
javac -J-Xmx256m -J-XX:ActiveProcessorCount=1 -J-XX:TieredStopAtLevel=1 -proc:none -sourcepath '' \
    --release 21 -cp "$cp" -d "$out" "$out"/*.java \
    "$core"/data/{JsonTables,VariantTable,FurnitureTable,FoodTable,SkillXpTable,ActXpTable}.java \
    "$core"/{compat/MachineXpTable,crafting/RecipeSkills,crafting/SkyWorkings}.java \
    "$core"/{loot/FieldFinds,skills/PerkUses,critters/vat/GenomeStrips}.java \
    "$root"/libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/hunt/FieldFind.java \
    mods/exile-legends/src/main/java/com/cybersicilian/exile_legends/emporium/Oddments.java \
    libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/recipes/IdPatterns.java \
    "$core"/client/perf/FurnitureLeaves.java "$core"/mixin/perf/{FurnitureLeaves,VariantList}Mixin.java \
    "$root"/tools/perf/{frames/OfflineMixin,state-memory/Sizes}.java tools/perf/variants/*.java
cd "$out"
python3 -B - <<'PY'
import zipfile
with zipfile.ZipFile("probe.jar", "w") as z:
    z.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\nPremain-Class: Sizes\n\n")
    z.write("Sizes.class")
PY
vm=(java -ea -XX:+UseG1GC -Xms128m -Xmx768m -XX:ActiveProcessorCount=1 -XX:CICompilerCount=2
    -javaagent:probe.jar --add-opens=java.base/java.util=ALL-UNNAMED --add-opens=java.base/java.lang=ALL-UNNAMED)
"${vm[@]}" -cp "$out:$cp" WeaveVariantData
"${vm[@]}" -cp "$out:$cp" CheckVariantTables "$inputs/release" "$inputs/source"
"${vm[@]}" -cp "$out:$cp" CheckRecipeVariants "$inputs"
"${vm[@]}" -cp "$out:$cp" CheckStockVariants "$inputs/release/emporium.json" "$inputs/source/emporium.json"
for trial in 'off false false false' 'leaves false true false' 'on false true true' \
             'compact true true true' 'control true false false'; do
    read -r mode compact data selectors <<< "$trial"
    echo "trial $mode"
    "${vm[@]}" -XX:+UseStringDeduplication "-Dexilecraft.compact=$compact" -cp "$out/woven:$out:$cp" \
        "-Dexilecraft.optimize.variantData=$data" "-Dexilecraft.optimize.variantSelectors=$selectors" CheckVariantData \
        "$inputs/release/furniture.tsv" "$inputs/release/variants.tsv" "$inputs/source/variants.tsv" \
        "$inputs/extra/furniture.tsv" "$inputs/extra/variants.tsv" \
        "$inputs"/{release,source,extra}/multipart.tsv | tee "$mode.log"
    grep -E '^(result |weighted |rejection |invalid )' "$mode.log" > "$mode.out"
done
for mode in leaves on compact control; do diff -u off.out "$mode.out"; done
python3 -B - <<'PY'
from pathlib import Path
import re

def sample(name):
    rows = Path(name + ".log").read_text()
    windows = [tuple(map(int, row)) for row in re.findall(r"^window (\d+) parsed=(\d+) bytes=(\d+)", rows, re.M)]
    if len(windows) != 32:
        raise AssertionError(f"{name}: missing windows")
    return windows

for old, new in [("off", "on"), ("control", "compact")]:
    base, current = sample(old), sample(new)
    changes = []
    for (idx, count, a), (other, matches, b) in zip(base, current):
        assert idx == other and count == matches and b <= a
        changes.append(a - b)
    assert min(changes) > 0
    print(new, "bytes saved per window (min, mean, max)", min(changes), sum(changes) // len(changes), max(changes))
PY
