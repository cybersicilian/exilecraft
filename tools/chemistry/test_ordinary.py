import json
import unittest

from balance import audit, vector
from capture_ordinary import REFUNDS
from ordinary import SOURCE
from stock import ASSETS, compile_stock


class Ordinary(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        elements = json.loads((ASSETS / "makeup.json").read_text())["elements"]
        cls.bills = {k: vector(row, elements.keys()) for k, row in compile_stock(ASSETS).items()}

    def test_retained(self):
        graph = json.loads(SOURCE.read_text())
        self.assertEqual(len(graph["recipes"]), 107)
        self.assertFalse(list(audit(graph["recipes"], self.bills, graph["tags"], REFUNDS)))
        self.assertEqual(self.bills["minecraft:copper_trapdoor"]["Cu"], 3 * self.bills["minecraft:copper_ingot"]["Cu"])

    def test_washing(self):
        for metal, side in (("iron", "redstone"), ("gold", "quartz"), ("copper", "clay_ball")):
            nugget = ("create:" if metal == "copper" else "minecraft:") + metal + "_nugget"
            row = {"type": "create:splashing", "ingredients": ["create:crushed_raw_" + metal],
                   "results": [{"id": nugget, "count": 9}, {"id": "minecraft:" + side, "chance": 0.5}]}
            self.assertFalse(list(audit({"wash": row}, self.bills, {}, {})))
            row["results"][0]["count"] = 10
            self.assertEqual(next(audit({"wash": row}, self.bills, {}, {}))[2], "unbalanced")
