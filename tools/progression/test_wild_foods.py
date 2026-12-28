"""Check the kept wild foods, the shared variety credit and their actual drops and cooking routes.

    python3 tools/progression/test_wild_foods.py --index /path/to/index
"""
import argparse
import json
from pathlib import Path

import check_foods as foods
import world


def read(path):
    return json.loads(Path(path).read_text(encoding="utf-8"))


def check_forage(pack):
    # NuzzleEntity and SlabberEntity read FOOD. SiftGrazeGoal reads a block tag, not a recipe.
    stalks = {"the_sift:" + key for key in ("overgrown_fronds", "overgrown_chard",
                                            "overgrown_stalks", "siftslate_stalks")}
    bushes = {"the_sift:coral_bush", "the_sift:bright_coral_bush"}
    growths = {"the_sift:coral_growth", "the_sift:bright_coral_growth"}
    assert stalks <= pack.resolve("the_sift:item/slabber_food")
    assert stalks | bushes <= pack.resolve("the_sift:item/nuzzle_food")
    assert growths <= pack.tags["the_sift:block/nuzzle_grazing"]
    # world.load includes the jar's block tags. Require rechecking if a local pack overrides grazing.
    root = Path(foods.build.ROOT)
    for folder in ("datapacks/*/data", "mods/*/src/main/resources/data"):
        assert not list(root.glob(folder + "/the_sift/tags/block/nuzzle_grazing.json")), folder
    for item in stalks | bushes | growths:
        assert item in pack.items and item not in pack.cut, item
    print("4 shared forage plants, 2 coral bushes and 2 grazed coral growths checked")



def check(index):
    root = Path(foods.EXILE)
    rows = foods.load_dir("foods")
    roster = {e["id"]: e["change"] for family in ("fauna", "the-sift", "afflictions")
              for e in read(root / "progression" / (family + ".json"))["entries"]}
    tables = foods.loot_tables(index)
    pack = world.load(index)
    check_forage(pack)
    sources = {}
    for mob in read(root / "taxonomy/species/fossilslegacy.json"):
        raw = "fossilslegacy:raw_" + mob
        cooked = "fossilslegacy:cooked_" + mob
        if raw not in roster:
            continue
        if roster[raw] != "keep":
            assert raw not in rows and cooked not in rows, mob
            continue
        sources[raw] = cooked
        key = "fossilslegacy:entities/" + mob
        drops = foods.drops(tables[key], tables, pack, {key})
        assert {i for i in drops if i.startswith("fossilslegacy:raw_")} == {raw}, (mob, drops)
        for item, family in ((raw, "raw_revived_meat"), (cooked, "roast_revived_meat")):
            assert rows[item][1]["variety"] == family, item
    assert len(sources) == 19, sources
    for animal in ("sifter", "slabber", "nuzzle"):
        sources[f"the_sift:raw_{animal}_meat"] = f"the_sift:cooked_{animal}_meat"
    for item in ("the_sift:blubby_berries", "werewolves:wolf_berries"):
        row = rows[item][1]
        assert roster[item] == "keep" and row["group"] == "fruit" and row["vitamins"] > 0, item
    for raw, cooked in sources.items():
        assert roster[raw] == roster[cooked] == "keep", raw
        for item, group in ((raw, "raw_meat"), (cooked, "cooked")):
            row = rows[item][1]
            assert row["group"] == group and row["protein"] > 0 and row["carbs"] == 0, item
        assert rows[raw][1]["poison"] > 0 and not rows[cooked][1].get("poison"), raw
    modes = {"minecraft:campfire_cooking", "minecraft:smelting", "minecraft:smoking"}
    routes = {i: set() for i in sources}
    for key, recipe in pack.recipes.items():
        if key in pack.disabled or not pack.possible(recipe) or recipe.get("type") not in modes:
            continue
        outputs, ingredients = world.recipe_io(recipe, pack)
        for _, choices in ingredients:
            for item in sources.keys() & choices:
                if sources[item] in outputs:
                    routes[item].add(recipe["type"])
    for raw, found in routes.items():
        assert found == modes, (raw, modes - found)
    print(f"{len(sources)} meat pairs, {sum(map(len, routes.values()))} cooking routes and 2 berries checked")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--index", required=True)
    check(parser.parse_args().index)
