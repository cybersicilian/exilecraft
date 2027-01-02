"""Extract closed, concrete ingredient bills from a local Moonlight recipe cache."""
from collections import defaultdict
from pathlib import Path
import argparse
import json
import sys
from balance import expand
from timber import DATA, timber
from stock import ASSETS

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "progression"))
from manufacturing.wood import resolve


def swap_ingredients(row, items):
    if row.get("type") != "minecraft:crafting_shaped":
        return row
    def swap(value):
        if not isinstance(value, dict) or value.get("type") != "moonlight:block_type_swap":
            return value
        if value.keys() - {"type", "ingredient", "from", "to", "block_type"}:
            raise ValueError("unknown wood swap properties")
        if set(value["ingredient"]) not in ({"item"}, {"tag"}):
            raise ValueError("unsupported nested swap")
        return resolve(value, items)
    return dict(row, key={k: swap(v) for k, v in row["key"].items()})


def collect(recipes, items, stock):
    ids = items.keys() | recipes.keys()
    species = {"minecraft:" + name for name in
               ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry")}
    candidates = {}
    for product, alternatives in recipes.items():
        if len(alternatives) != 1 or not product.startswith("everycomp:"):
            continue
        row = alternatives[0]
        if row.get("type") != "minecraft:crafting_shaped":
            continue
        keys = row["key"]
        for value in keys.values():
            if isinstance(value, dict) and value.get("type") == "moonlight:block_type_swap":
                if value.get("block_type") == "minecraft:wood_type":
                    species.add(value["to"])
        try:
            outcome, = expand(swap_ingredients(row, ids), {}, {})
        except (KeyError, ValueError, TypeError):
            continue
        if set(outcome.outputs) != {product}:
            continue
        candidates[product] = [outcome.outputs[product], dict(outcome.inputs)]
    known = set(timber(items, species)) | {k for k in stock if not k.startswith("everycomp:")}
    chosen = {}
    while True:
        size = len(chosen)
        for product, recipe in candidates.items():
            if product not in known and recipe[1].keys() <= known:
                chosen[product] = recipe
                known.add(product)
        if len(chosen) == size:
            return {"species": sorted(species), "recipes": chosen}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("recipe_dir", type=Path)
    args = parser.parse_args()
    rows = defaultdict(list)
    for path in sorted(args.recipe_dir.rglob("*.json")):
        row = json.loads(path.read_text())
        result = row.get("result")
        if isinstance(result, dict) and "id" in result:
            rows[result["id"]].append(row)
    data = collect(rows, json.loads((ASSETS / "makeup.json").read_text())["items"],
                   json.loads((ASSETS / "element_counts.json").read_text()))
    if not data["recipes"]:
        raise ValueError("no resolved timber recipes")
    DATA.write_text(json.dumps(data, indent=1, sort_keys=True) + "\n")
