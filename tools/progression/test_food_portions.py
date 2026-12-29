"""Check whole dishes against their actual servings and quoted numbers against the food table (#3751).

python3 tools/progression/test_food_portions.py --index DIR
"""
import argparse
import csv
from pathlib import Path
import re

import check_foods
import world

FIELDS = ("calories", *check_foods.NUTRIENTS)
CLAIM = re.compile(r"Food row: (\d+) kcal, tier (\w+)(?:, table effect (\w+))?")
PANCAKES = ("", "cherry_blossom_", "chocolate_", "honey_", "pumpkin_", "vegetable_")


def serving_pairs():
    for flavor in PANCAKES:
        serving = "rusticdelight:" + flavor + "pancake"
        yield serving + "s", serving, 6
    yield "culturaldelights:rustic_loaf", "culturaldelights:rustic_loaf_slice", 4
    yield "oceansdelight:elder_guardian_slab", "oceansdelight:elder_guardian_slice", 9


def quotes(ledger, table):
    checked = 0
    for row in ledger:
        assert None not in row and row["notes"] is not None, ("food ledger width", row["item"])
        key = row["item"]
        match = CLAIM.search(row["notes"])
        if not match or key not in table:
            continue
        food = table[key]
        expected = (str(food["calories"]), food["tier"], food.get("table_effect"))
        assert match.groups() == expected, (key, match.groups(), expected)
        checked += 1
    assert checked, "missing ledger claims"
    return checked


def check(table, recipes):
    for whole, piece, n in serving_pairs():
        for key in FIELDS:
            assert table[whole][key] == n * table[piece][key], (whole, key, n, piece)
        cuts, grids, joins = [], [], []
        for recipe in recipes.values():
            if not isinstance(recipe, dict):
                continue
            ingredients = recipe.get("ingredients")
            if not isinstance(ingredients, list):
                continue
            result = recipe.get("result")
            if recipe.get("type") == "farmersdelight:cutting" and ingredients == [{"item": whole}]:
                for drop in result or []:
                    item = drop.get("item") if isinstance(drop, dict) else None
                    if isinstance(item, dict) and item.get("id") == piece:
                        cuts.append(item.get("count", 1))
            if recipe.get("type") != "minecraft:crafting_shapeless" or not isinstance(result, dict):
                continue
            if ingredients == [{"item": whole}] and result.get("id") == piece:
                grids.append(result.get("count", 1))
            if result.get("id") == whole and {"item": piece} in ingredients:
                parts = [x for x in ingredients if x != {"item": "minecraft:bowl"}]
                assert all(x == {"item": piece} for x in parts), (whole, ingredients)
                joins.append((len(parts), result.get("count", 1)))
        assert set(cuts) == {n}, (whole, cuts)
        if whole.startswith("rusticdelight:"):
            assert grids and joins, whole
        if whole == "culturaldelights:rustic_loaf":
            assert joins, whole
        assert all(x == n for x in grids), (whole, grids)
        assert all(x == (n, 1) for x in joins), (whole, joins)
        print(f"{whole} = {n} × {piece}, board {cuts}, grid {grids}, reassembly {joins}")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--index", required=True)
    args = cli.parse_args()
    foods = {key: row for key, (_, row) in check_foods.load_dir("foods").items()}
    with (Path(check_foods.build.ROOT) / "docs/progression/ledger/food.csv").open(encoding="utf-8", newline="") as f:
        print(quotes(csv.DictReader(f), foods), "food notes checked")
    check(foods, world.load(args.index).recipes)
