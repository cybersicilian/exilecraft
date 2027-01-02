import json
import unittest
from balance import audit, vector
from stock import ASSETS, compile_stock


class Joinery(unittest.TestCase):
    def test_wood_alternatives(self):
        table = json.loads((ASSETS / "makeup.json").read_text())
        bills = {k: vector(row, table["elements"].keys()) for k, row in compile_stock(ASSETS).items()}
        woods = "oak spruce birch jungle acacia dark_oak mangrove cherry bamboo crimson warped"
        tags = {"minecraft:planks": ["minecraft:" + w + "_planks" for w in woods.split()]}
        recipes = {}
        for output, ingredient, count, n in (
                ("crafting_table", {"tag": "minecraft:planks"}, 4, 1),
                ("chest", {"tag": "minecraft:planks"}, 8, 1),
                ("stick", {"tag": "minecraft:planks"}, 2, 4),
                ("stick", "minecraft:bamboo", 2, 1),
                ("bamboo_block", "minecraft:bamboo", 9, 1),
                ("bamboo_planks", "minecraft:stripped_bamboo_block", 1, 2)):
            recipes[len(recipes)] = {"type": "minecraft:crafting_shapeless",
                                      "ingredients": [ingredient] * count,
                                      "result": {"id": "minecraft:" + output, "count": n}}
        self.assertFalse(list(audit(recipes, bills, tags, {})))
        for plank in tags["minecraft:planks"]:
            self.assertEqual(set(table["items"][plank].split()), set(bills[plank]))
        bills["minecraft:warped_planks"]["C"] -= 1
        self.assertEqual(next(audit(recipes, bills, tags, {}))[2], "unbalanced")
