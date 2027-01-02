from collections import Counter
import json
import unittest

from balance import audit, vector
from storage_stock import SOURCE, TAGS, recipes, log_stock
from stock import ASSETS, compile_stock


class Storage(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.graph = json.loads(SOURCE.read_text())
        elements = json.loads((ASSETS / "makeup.json").read_text())["elements"]
        cls.bills = {k: vector(row, elements.keys()) for k, row in compile_stock(ASSETS).items()}

    def test_storage_patterns(self):
        rows = dict(recipes(self.graph))
        self.assertEqual(len(rows), 328)
        rows["cordage"] = self.graph["cordage"]
        self.assertFalse(list(audit(rows, self.bills, TAGS, {})))
        self.assertEqual(self.bills["exile_core:oak_chest"]["Cu"], 512)
        self.assertEqual(self.bills["exile_core:oak_barrel"]["Cu"], 1024)
        self.assertEqual(self.bills["exile_core:specimen_case"]["Si"],
                         self.bills["minecraft:glass_pane"]["Si"] * 3)
        # Any newly admitted copper-free substitute must invalidate the old bill.
        tags = dict(TAGS, **{"c:rods/copper": ["minecraft:stick"]})
        self.assertEqual(next(audit(rows, self.bills, tags, {}))[2], "unbalanced")

    def test_all_stump_sources(self):
        checked = 0
        for wood, family in self.graph["woods"].items():
            if "logs" not in family:
                continue
            checked += 1
            stump = self.bills["exile_core:" + wood + "_crafting_stump"]
            self.assertTrue(family["logs"])
            for key in family["logs"]:
                cost = Counter(stump)
                if not key.split(":")[1].startswith("stripped_"):
                    cost.update(self.bills["exile_tinkers:bark_strip"])
                self.assertLessEqual(cost, Counter(log_stock(key, family["board"], self.bills)), key)
        self.assertEqual(checked, 81)
