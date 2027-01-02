import json
import unittest
from balance import audit, vector
from capture_timber import swap_ingredients
from stock import ASSETS, compile_stock
from timber import DATA, fibre


class Timber(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.chart = json.loads((ASSETS / "makeup.json").read_text())
        cls.bills = {k: vector(row, set(cls.chart["elements"])) for k, row in compile_stock(ASSETS).items()}

    def test_mill(self):
        b = self.bills
        for s, n in b["minecraft:oak_log"].items():
            board = b["minecraft:oak_planks"][s]
            self.assertEqual(n, 6 * board + b["immersiveengineering:sawdust"][s] + b["immersive_weathering:oak_bark"][s])
            self.assertEqual(board, 2 * b["minecraft:oak_slab"][s])
            self.assertEqual(board, 2 * b["minecraft:stick"][s])
        self.assertEqual(b["minecraft:oak_planks"], fibre(64))

    def test_generated_batches(self):
        recipes = json.loads(DATA.read_text())["recipes"]
        self.assertTrue(recipes)
        for product, (count, inputs) in recipes.items():
            paid = self.bills[product]
            self.assertEqual(paid.keys(), set().union(*(self.bills[i] for i in inputs)), product)
            for s in paid:
                self.assertEqual(paid[s] * count, sum(n*self.bills[i].get(s, 0) for i,n in inputs.items()), product)

    def test_hardware(self):
        b = self.bills
        window = b["mcwwindows:window_base"]
        for style in ("centre_bar", "half_bar"):
            self.assertEqual(b["mcwwindows:window_" + style + "_base"], window)
        for symbol, amount in window.items():
            self.assertEqual(amount * 4, b["minecraft:glass"].get(symbol, 0)
                             + 8 * b["minecraft:stick"].get(symbol, 0))
        for kind, sticks in (("door", 7), ("drawer", 4)):
            bill = b["mcwfurnitures:cabinet_" + kind]
            self.assertEqual(bill["Fe"], b["minecraft:iron_nugget"]["Fe"])
            self.assertEqual(bill["C"], b["minecraft:chest"]["C"] + sticks * b["minecraft:stick"]["C"])

    def test_live_swap(self):
        key = "everycomp:hc/aether/skyroot_bench"
        def swap(form):
            return {"ingredient": {"item": "minecraft:oak_" + form}, "from": "minecraft:oak",
                    "to": "aether:skyroot", "type": "moonlight:block_type_swap"}
        recipe = {"type": "minecraft:crafting_shaped", "pattern": ["AAA", "AA ", "BBB"],
                  "key": {"A": swap("planks"), "B": swap("slab")}, "result": {"id": key, "count": 2}}
        row = swap_ingredients(recipe, self.bills)
        self.assertFalse(list(audit({"bench": row}, self.bills, {}, {})))
        row["result"]["count"] = 3
        self.assertEqual(next(audit({"bench": row}, self.bills, {}, {}))[2], "unbalanced")
        recipe["key"]["A"]["to"] = "unknown:absent"
        row = swap_ingredients(recipe, self.bills)
        self.assertEqual(next(audit({"bench": row}, self.bills, {}, {}))[2], "unsupported")
