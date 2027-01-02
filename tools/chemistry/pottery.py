"""Pottery stock from the paid shape, batch size and moisture lost on firing."""
from fractions import Fraction
import json
from balance import positive


def pottery(data, clay):
    def read(path):
        return json.loads(path.read_text())
    def scale(row, n):
        return {s: amount * n for s, amount in row.items()}
    def dry(row):
        water = row.get("H", 0) / 2
        if row["O"] <= water:
            raise ValueError("insufficient oxygen for moisture")
        return {**{k: v for k, v in row.items() if k != "H"}, "O": row["O"] - water}

    rows = {}
    recipes = data / "exile"
    for path in sorted((recipes / "clay_forming").glob("*.json")):
        shape = read(path)
        cells = sum(line.count("#") for layer in shape["layers"] for line in layer)
        rows[shape["result"]] = scale(clay, Fraction(positive(cells), 16 * positive(shape["count"])))
    for row in read(recipes / "kiln_firing/pottery.json")["entries"]:
        key = row["input"]
        if key == "#exile_core:pottery/clay_blocks":
            stock = scale(clay, 4)
        elif key == "exile_core:kiln_bricks":
            recipe = read(data / "recipe/kiln_bricks.json")
            if recipe["type"] != "minecraft:crafting_shapeless" or recipe["result"]["id"] != key:
                raise ValueError("changed kiln brick recipe")
            mix = {}
            for ingredient in recipe["ingredients"]:
                if set(ingredient) != {"item"}:
                    raise ValueError("unknown kiln brick ingredient")
                for s, amount in rows[ingredient["item"]].items():
                    mix[s] = mix.get(s, 0) + amount
            stock = rows[key] = scale(mix, Fraction(1, positive(recipe["result"]["count"])))
        elif key in rows:
            stock = rows[key]
        else:
            raise ValueError("unknown pottery stock " + key)
        # Vanilla bowls also come from wood. Their stack identity needs provenance.
        if row["result"] != "minecraft:bowl":
            rows[row["result"]] = scale(dry(stock), Fraction(1, positive(row["count"])))
    return rows
