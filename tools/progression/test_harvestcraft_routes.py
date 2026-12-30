"""Check crops, routes and serving identity against effective recipes. Pass --index DIR [--suppliers FILE]."""
import argparse
import json
import sys
from collections import defaultdict
from pathlib import Path

import check_foods
import world

ROOT = Path(world.ROOT)
sys.path.insert(0, str(ROOT / "tools/progression/generators/food"))
import fit_harvestcraft as fit
from harvestcraft_table import CORE, CROPS, EXT, TREES, UTENSILS
from harvestcraft_meals import FILLINGS


def planting_conditions(problems):
    def ids(path):
        rows = json.loads((Path(fit.DP) / path).read_text())["values"]
        return {x["id"] if isinstance(x, dict) else x for x in rows}

    crops = ids("minecraft/tags/block/crops.json")
    bands = json.loads((Path(check_foods.EXILE) / "crop_bands/crops.json").read_text())["crops"]
    seasons = {s: ids(f"sereneseasons/tags/block/{s}_crops.json")
               for s in ("spring", "summer", "autumn", "winter")}
    kept = set()
    for garden, stems in fit.GARDEN_CROPS.items():
        for stem in set(stems.split()).intersection(fit.CROP_KEEP):
            block = f"{CROPS}:pam{stem}crop"
            kept.add(block)
            if block not in crops or (stem != "whitemushroom" and block not in bands):
                problems.append(f"lost field conditions for {block}")
            if {s for s, group in seasons.items() if block in group} != set(fit.GARDENS[garden][1]):
                problems.append(f"wrong seasons for {block}")
    if len(kept) != len(fit.CROP_KEEP):
        problems.append("missing wild source for a kept crop")
    kinds = ROOT / "mods/exile-genomics/src/main/resources/data/exile_genomics/exile_genomics/kind/crop.json"
    genes = json.loads(kinds.read_text())
    if CROPS in genes["exclude_namespaces"]:
        problems.append("breeding excludes HarvestCraft")
    for cross in genes["mutations"]:
        for block in [*cross["parents"], cross["child"]]:
            if block.startswith(CROPS + ":") and block not in kept:
                problems.append(f"mutation needs a retired crop {block}")


def sources(pack, recipes, problems):
    planting_conditions(problems)
    # Include the registered ids even when a separate path cooks or crafts a retired item.
    retired = set(fit.retired_planting_recipes())
    hidden = {item for item, row in pack.last.items() if row["change"] in {"hide", "merge", "cut"}}
    retired |= {item for item in hidden if item.startswith((CROPS + ":", TREES + ":"))
                and item.endswith(("seeditem", "_sapling"))}
    retired |= {EXT + ":" + x + "item" for x in ("pralines", "figbar", "chocovoxels")}
    for rid, (outs, inputs) in recipes.items():
        for item in retired.intersection(outs):
            problems.append(f"{rid} recreates {item}")
        for label, ids in inputs:
            if ids & retired and not (ids - retired):
                problems.append(f"{rid} still requires {label}")
    swaps = json.loads((Path(check_foods.EXILE) / "ingredient_swaps/harvestcraft.json").read_text())["swaps"]
    expected = {CROPS + ":" + key + "item": value for key, (value, _) in fit.CROP_MERGE.items()}
    expected.update({CROPS + ":" + key + "seeditem": seed for key, (_, seed) in fit.CROP_MERGE.items() if seed})
    expected.update({TREES + ":" + fit.tree_fruit(k): v for k, v in fit.TREE_MERGE.items()})
    for item, target in expected.items():
        if swaps.get(item) != target or target in hidden or target not in pack.items:
            problems.append(f"missing kept ingredient {item} -> {target}")
    gardens = Path(fit.WILD) / "loot_table/gameplay/wild_garden"
    for kind, stems in fit.GARDEN_CROPS.items():
        pools = json.loads((gardens / (kind + ".json")).read_text())["pools"]
        pools_by_rich = {bool(pool.get("conditions")): {e["name"] for e in pool["entries"]} for pool in pools}
        for stem in stems.split():
            need = set(fit.kept_crop(stem))
            rich = fit.crop_act(stem, {i: pack.last.get(i, {}).get("act", "0") for i in need}) >= 3
            if not need <= pools_by_rich.get(rich, set()) or (rich and need & pools_by_rich.get(False, set())):
                problems.append(f"{kind} garden has wrong source or tier for {stem}")
        for ids in pools_by_rich.values():
            if ids & (retired | {"exile_wilderness:truffle"}):
                problems.append(f"{kind} garden grows a retired seed or a truffle")
    sniff = json.loads((Path(fit.DP) / "minecraft/loot_table/gameplay/sniffer_digging.json").read_text())
    dug = {e.get("name") for pool in sniff["pools"] for e in pool["entries"]}
    for stem, (act, *_) in fit.CROP_KEEP.items():
        fruit, seed = fit.kept_crop(stem)
        out, inputs = recipes.get(seed, ([], []))
        if seed not in out or not any(fruit in ids for _, ids in inputs):
            problems.append(f"missing seed conversion for {stem}")
        if act >= 3 and seed not in dug:
            problems.append(f"sniffer lost {seed}")
    if dug & retired:
        problems.append("sniffer digs a retired seed")
    stocks = fit.rootstocks()["species"]
    for rid, recipe in fit.orchard.grafts(stocks).items():
        for part in recipe["ingredients"]:
            item = part["item"]
            if item not in pack.items or item in pack.cut or pack.last.get(item, {}).get("change") in {"hide", "merge", "cut"}:
                problems.append(f"unavailable graft stock {item} in {rid}")
        if recipes.get(rid) != world.recipe_io(recipe, pack):
            problems.append(f"wrong stock, scion or result for {rid}")
    for stem in fit.TREE_KEEP:
        if fit.HABIT.get(stem) != "vine" and not fit.grown(stem):
            problems.append(f"missing orchard species {stem}")
    for stem in ("fig", "kiwi", "peach"):
        rid = "fruitsdelight:graft/" + stem + "_sapling"
        if "exile_core:" + stem + "_seed" not in recipes.get(rid, ([], []))[0]:
            problems.append(f"missing {rid}")
    for name, kept in {"pasta": {"farmersdelight:raw_pasta"}, "salt": {"chemlib:sodium_chloride_dust"},
                       "peppers": {"rusticdelight:bell_pepper_red", "expandeddelight:chili_pepper"}}.items():
        if not kept <= pack.resolve("c:item/" + name):
            problems.append(f"missing kept ingredient in #c:{name}")
    return hidden | retired


def kitchen(pack, recipes, unavailable, problems):
    table = {k: row for k, (_, row) in check_foods.load_dir("foods").items()}
    for path, kept in (("figbar", "figpie"), ("pralines", "candiedpecans"), ("chocovoxels", "cookiesandmilk")):
        item = (CORE if kept == "cookiesandmilk" else EXT) + ":" + kept + "item"
        if item not in recipes.get(item, ([], []))[0] or item not in table or EXT + ":" + path + "item" in table:
            problems.append(f"wrong survivor or duplicate food credit for {item}")
    for fruit, filling in FILLINGS.items():
        for form in ("pie", "cobbler"):
            item = EXT + ":" + fruit + form + "item"
            out, inputs = recipes.get(item, ([], []))
            filled = form == "cobbler"
            if (item not in out or item not in table or any(ids == {filling} for _, ids in inputs) != filled
                    or (table.get(item, {}).get("tier") == "complex") != filled):
                problems.append(f"wrong preparation or reward for {item}")
    for rid, middle in ((CORE + ":tool_bakeware", " "), ("exile_core:dedupe/handcrafted/terracotta_thick_pot", "C")):
        recipe = pack.recipes.get(rid, {})
        if rid not in recipes or recipe.get("pattern") != ["###", "#" + middle + "#", "###"]:
            problems.append(f"lost separate terracotta route {rid}")
        if middle == "C" and recipe.get("key", {}).get("C") != {"item": "minecraft:clay_ball"}:
            problems.append(f"lost pot centre {rid}")
    honey = "minecraft:sugar_from_honey_bottle"
    if (CORE + ":sugar_x8_honey" in recipes or recipes.get(honey) != (["minecraft:sugar"],
            [("minecraft:honey_bottle", {"minecraft:honey_bottle"})])
            or pack.recipes[honey]["result"].get("count") != 3):
        problems.append("honey bottle should give three sugar once")
    utensils = {CORE + ":" + item for item in UTENSILS}
    provided, used = set(), set()
    links = defaultdict(lambda: defaultdict(list))
    for rid, (outs, inputs) in recipes.items():
        provided.update(utensils.intersection(outs))
        if not rid.startswith((CORE + ":", EXT + ":")):
            continue
        if "minecraft:charcoal" in outs:
            problems.append(f"unfired coconut makes charcoal at {rid}")
        for label, ids in inputs:
            live = (ids & pack.items) - unavailable
            if not live:
                problems.append(f"{rid} needs a kept source of {label}")
                continue
            used.update(live & utensils)
            if not rid.startswith(EXT + ":"):
                continue
            for ns in sorted({i.partition(":")[0] for i in live} - {CORE, EXT, "minecraft"}):
                own = sorted(i for i in live if i.startswith(ns + ":"))
                links[ns][rid].append({"ingredient": label, "sources": own, "alternatives": sorted(live.difference(own))})
    for item in utensils - (provided & used):
        problems.append(f"lost tool or all consumers of {item}")
    return links


def check(index, report=None):
    pack = world.load(index)
    recipes = {rid: world.recipe_io(recipe, pack) for rid, recipe in pack.recipes.items()
               if rid not in pack.disabled and pack.possible(recipe)}
    problems = []
    hidden = sources(pack, recipes, problems)
    links = kitchen(pack, recipes, hidden, problems)
    if report:
        Path(report).write_text(json.dumps(links, sort_keys=True, separators=(",", ":")) + "\n")
    print(f"{len(recipes)} effective recipes, {len(links)} external ingredient suppliers for Food Extended")
    return problems


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--index", required=True)
    parser.add_argument("--suppliers", help="Write one record per supplier, recipe and ingredient with substitutes.")
    args = parser.parse_args()
    errors = check(args.index, args.suppliers)
    for error in errors:
        print(error)
    sys.exit(bool(errors))
