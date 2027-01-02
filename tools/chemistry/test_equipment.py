import json
import unittest
from balance import audit, vector
from stock import ASSETS, compile_stock


class Equipment(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        elements = json.loads((ASSETS / "makeup.json").read_text())["elements"]
        cls.bills = {k: vector(v, elements.keys()) for k, v in compile_stock(ASSETS).items()}

    def test_smithing(self):
        def item(name):
            return {"item": "minecraft:" + name}
        rows = {part: {"type": "minecraft:smithing_transform",
                       "base": item("diamond_" + part),
                       "addition": item("netherite_ingot"),
                       "template": item("netherite_upgrade_smithing_template"),
                       "result": {"id": "minecraft:netherite_" + part}}
                for part in "axe hoe pickaxe shovel sword helmet chestplate leggings boots".split()}
        self.assertFalse(list(audit(rows, self.bills, {}, {})))
        row = rows["axe"]
        for patch in ({"count": 2}, {"components": {}}, {"count": False}):
            modified = dict(row, result=dict(row["result"], **patch))
            self.assertEqual(next(audit({"bad": modified}, self.bills, {}, {}))[2], "unsupported")
        row["addition"] = item("gold_ingot")
        self.assertIn("W", next(audit(rows, self.bills, {}, {}))[3])
        row["template"] = item("unknown")
        self.assertEqual(next(audit(rows, self.bills, {}, {}))[2], "missing")

    def test_recycling(self):
        gear = ["iron_shovel", "iron_axe", "chainmail_boots", "iron_horse_armor"]
        row = {"type": "minecraft:blasting", "ingredient": ["minecraft:" + k for k in gear],
               "result": {"id": "minecraft:iron_nugget"}}
        self.assertFalse(list(audit({"recycle": row}, self.bills, {}, {})))
        row["result"]["count"] = 10
        self.assertEqual(next(audit({"recycle": row}, self.bills, {}, {}))[2], "unbalanced")
