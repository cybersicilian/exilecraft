"""Prove the pack's focus dependency graph and the separate glyph routes (#3751)."""
import argparse
import csv
import hashlib
import json
import tomllib
from collections import Counter, defaultdict
from pathlib import Path

import world
from repo_paths import CONTENT_INDEX

ROOT = Path(world.ROOT)
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"
BLANK = "goety:empty_focus"
MODEL = "goety:bouldering_focus"
BENCH = "exile:arcana_bench"
APPARATUS = "ars_nouveau:enchanting_apparatus"
STORM = {"goety:" + name + "_focus" for name in ("bolting", "discharge", "lightning", "monsoon", "thunderstorm")}


def ingredients(recipe, pack):
    return {label for label, _ in world.recipe_io(recipe, pack)[1]}


def result(recipe):
    out = recipe.get("result") or recipe.get("output")
    if isinstance(out, dict):
        return out.get("id") or out.get("item")
    return out if isinstance(out, str) else None


def check(pack):
    errors = []

    def expect(test, what):
        if not test:
            errors.append(what)

    rows = {r["id"]: r for r in json.loads((CORE / "progression/goety.json").read_text())["entries"]}
    foci = {k for k, r in rows.items() if k.endswith("_focus") and r["change"] in ("keep", "gate")}
    bench = set(json.loads((CORE / "stations/arcana_bench.json").read_text())["recipes"])
    expect(len(foci) == 126 and rows[MODEL]["change"] == "hide", "registered focus set")
    expect(Counter(rows[i]["skill"] for i in foci - {BLANK}) == {"summoning": 23, "channeling": 102}, "casting skills")
    foundry = ROOT / "mods/exile-frontier/src/main/resources/data/exile_frontier/tags/item/site/foundry/foci_act5.json"
    loot = {entry["id"] for entry in json.loads(foundry.read_text())["values"] if entry["id"].endswith("_focus")}
    expect(loot == {k for k in foci if rows[k]["act"] == 5}, "Foundry focus drops disagree with Act 5")
    shop = ROOT / "mods/exile-legends/src/main/resources/data/exile_legends/exile/emporium/pool.json"
    stock = json.loads(shop.read_text())
    expect(MODEL not in stock and all(stock.get(k) == rows[k]["act"] for k in foci), "Emporium focus acts")
    sources = defaultdict(list)
    for key, r in pack.recipes.items():
        if isinstance(r, dict) and key not in pack.disabled and pack.possible(r):
            item = result(r)
            if item in foci or item == MODEL:
                sources[item].append(key)
    expect(not sources[MODEL], "model became obtainable")
    expect(set(sources[BLANK]) == {"goety:empty_focus_" + name for name in ["craft", "craft2", "burner"]}, "blank sources")
    parents = {}
    counts = Counter()
    for item in sorted(foci):
        if item != BLANK and len(sources[item]) != 1:
            errors.append(f"{item} needs one recipe, got {sources[item]}")
            continue
        parents[item] = set()
        for key in sources[item]:
            r = pack.recipes[key]
            kind = r["type"]
            expect(pack.enabled(r) and item not in pack.cut, key + " unavailable")
            if item != BLANK:
                counts[kind] += 1
            if kind == "minecraft:crafting_shaped":
                expect(key in bench and rows[item].get("station") == BENCH, key + " wrong bench")
            elif kind == APPARATUS:
                expect(rows[item].get("station") == APPARATUS and 0 < r.get("sourceCost", 0)
                       and 0 < len(r.get("pedestalItems", [])) <= 8, key + " invalid apparatus")
            elif kind == "goety:ritual":
                expect(item in STORM and r.get("craftType") == "storm" and rows[item].get("station") == "goety:dark_altar",
                       key + " missing weather requirement")
            else:
                expect(item == BLANK and kind == "goety:cursed_infuser_recipes", key + " wrong station")
            for x in ingredients(r, pack):
                if x.startswith("#"):
                    expect(pack.resolve(world.tag_key(x[1:])).difference(pack.cut), key + " empty " + x)
                else:
                    expect(x in pack.items and x not in pack.cut, key + " missing " + x)
                if x in foci:
                    parents[item].add(x)
                    expect(rows[x]["act"] <= rows[item]["act"], item + " precedes " + x)
    expect(counts == {APPARATUS: 77, "minecraft:crafting_shaped": 43, "goety:ritual": 5}, str(counts))
    reached = set()
    while new := {k for k, v in parents.items() if v <= reached} - reached:
        reached.update(new)
    expect(reached == foci, "unreachable through focus ingredients " + str(sorted(foci - reached)))
    for name, parent in [("glow_light", "soul_light"), ("illuminate", "glow_light"), ("soul_bolt", "soul_light"),
                         ("magic_bolt", "soul_bolt"), ("sword", "vexing"), ("soul_heal", "empty")]:
        expect("goety:" + parent + "_focus" in parents.get("goety:" + name + "_focus", ()), name + " lost " + parent)
    flight = set(ingredients(pack.recipes.get("goety:apparatus/focus/flying_focus", {}), pack))
    expect(rows["goety:flying_focus"]["act"] == 9 and {"#c:ingots/aluminum", "exile_tinkers:wing_membrane"} <= flight,
           "early flight")
    for name in ("dark_wand", "focus_bag", "pedestal", "dark_altar"):
        key = "goety:" + name
        expect(key in bench and key not in pack.disabled and result(pack.recipes.get(key, {})) == key, "missing " + key)

    with (ROOT / "docs/progression/ledger/ars.csv").open(newline="") as file:
        ledger = list(csv.DictReader(file))
    glyphs = {r["item"] for r in ledger if r["mod"] == "not_enough_glyphs" and ":glyph_" in r["item"]}
    expect(len(glyphs) == 44, "add-on glyph count")
    plow = "not_enough_glyphs:glyph_plow"
    expect(plow in glyphs and plow in pack.cut and (plow in pack.disabled or plow not in pack.recipes), "Plow returned")
    # The base mod has three spell parts without a glyph_ prefix. Use the progression label.
    tiers = {r["item"]: r["gate"].split()[1] for r in ledger
             if r["gate"].startswith(("Tier I glyph", "Tier II glyph", "Tier III glyph"))}
    expect(Counter(tiers.values()) == {"I": 55, "II": 39, "III": 24}, "glyph tiers in the spell books")
    expect(glyphs - {plow} <= tiers.keys(), "missing add-on glyph routes")
    for key in sorted(tiers):
        r = pack.recipes.get(key, {})
        expect(key not in pack.disabled and key not in pack.cut and r.get("type") == "ars_nouveau:glyph"
               and result(r) == key and r.get("exp") == 0 and pack.enabled(r), key + " scribing")
    for glyph, school in [("harm", "evocation"), ("lightning", "lightning")]:
        r = pack.recipes.get("ars_nouveau:glyph_" + glyph, {})
        expect("#irons_spellbooks:" + school + "_focus" in ingredients(r, pack), glyph + " lost school")
    for short, label, count in [("projectile", "exile_core:arrow_rack", 1), ("projectile", "#minecraft:arrows", 1),
                                ("pierce", "#minecraft:arrows", 1), ("gravity", "tconstruct:tinkers_anvil", 2),
                                ("crush", "create:millstone", 1), ("split", "chipped:mason_table", 1)]:
        recipe = pack.recipes.get("ars_nouveau:glyph_" + short, {})
        quantities = Counter(name for name, _ in world.recipe_io(recipe, pack)[1])
        expect(quantities[label] == count, f"{short} needs {count} × {label}")
    # Scribing fees and casting circles follow the configured tier, independent of the late ingredient.
    index = tomllib.loads((ROOT / "pack/index.toml").read_text())
    indexed = {entry["file"]: entry["hash"] for entry in index["files"]}
    contingencies = [k for k in tiers if k.startswith("not_enough_glyphs:glyph_contingency_")]
    expect(len(contingencies) == 7, "contingency glyphs")
    for key in contingencies:
        path = "config/" + key.replace(":", "/") + ".toml"
        cfg = ROOT / "pack" / path
        content = cfg.read_bytes() if cfg.exists() else b""
        tier = tomllib.loads(content.decode()).get("general", {}).get("glyph_tier")
        expect(tier == 3 and tiers[key] == "III", key + " must be Archmage tier")
        expect(indexed.get(path) == hashlib.sha256(content).hexdigest(), key + " pack index")
        expect("minecraft:dragon_breath" in ingredients(pack.recipes.get(key, {}), pack), key + " dragon’s breath")
    heal = tomllib.loads((ROOT / "pack/config/ars_nouveau/glyph_heal.toml").read_text())["general"]
    expect(heal["enabled"] is False and heal["starter"] is False and "ars_nouveau:glyph_heal" not in pack.recipes,
           "duplicate Heal")
    expect("hexalia:censer" not in pack.disabled and result(pack.recipes.get("hexalia:censer", {})) == "hexalia:censer",
           "censer unavailable")
    return errors


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--index", default=CONTENT_INDEX)
    issues = check(world.load(parser.parse_args().index))
    if issues:
        raise SystemExit("\n".join(issues))
    print("125 filled foci, blank sources, storm rituals, 118 glyphs and censer passed.")
