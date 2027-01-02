import json
import unittest
from balance import audit, vector
from stock import ASSETS, compile_stock


class Staples(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        elements = json.loads((ASSETS / "makeup.json").read_text())["elements"]
        cls.bills = {k: vector(row, elements.keys()) for k, row in compile_stock(ASSETS).items()}

    def errors(self, recipe):
        tags = {"fluid/c:honey": ["create:honey", "create:flowing_honey"],
                "c:honey": ["minecraft:honey_bottle"]}
        returns = {"minecraft:honey_bottle": "minecraft:glass_bottle", "minecraft:milk_bucket": "minecraft:bucket"}
        return list(audit({"r": recipe}, self.bills, tags, returns))

    def test_honey_cycle(self):
        fluid = {"id": "create:honey", "amount": 250}
        drain = {"type": "create:emptying", "ingredients": ["minecraft:honey_bottle"],
                 "results": ["minecraft:glass_bottle", fluid]}
        self.assertFalse(self.errors(drain))
        fluid["amount"] += 1
        self.assertEqual(self.errors(drain)[0][2], "unbalanced")
        drain["results"].pop(0)
        self.assertEqual(self.errors(drain)[0][2], "unsupported")
        honey = {"type": "neoforge:tag", "amount": 250, "tag": "c:honey"}
        fill = {"type": "create:filling", "ingredients": ["minecraft:glass_bottle", honey],
                "results": ["minecraft:honey_bottle"]}
        self.assertFalse(self.errors(fill))
        honey["amount"] -= 1
        self.assertEqual([e[2] for e in self.errors(fill)], ["unbalanced"] * 2)
        honey["tag"] = "c:unknown"
        self.assertEqual(self.errors(fill)[0][2], "unsupported")

    def test_baking_and_returns(self):
        row = {"type": "minecraft:crafting_shaped", "pattern": ["AAA", "BCB", "DDD"],
               "key": dict(A="minecraft:milk_bucket", B="minecraft:sugar",
                           C="minecraft:egg", D="minecraft:wheat"), "result": "minecraft:cake"}
        self.assertFalse(self.errors(row))
        self.assertNotIn("Fe", self.bills["minecraft:cake"])
        row["pattern"][0] = "AA "
        self.assertEqual(self.errors(row)[0][2], "unbalanced")

    def test_rare_mill_drops(self):
        row = {"type": "create:milling", "ingredients": ["minecraft:wheat"],
               "results": [{"id": "create:wheat_flour"}, {"id": "create:wheat_flour", "count": 2, "chance": 0.25},
                           {"id": "minecraft:wheat_seeds", "chance": 0.25}]}
        self.assertFalse(self.errors(row))
        row["results"][-1]["count"] = 2
        self.assertTrue(self.errors(row))
