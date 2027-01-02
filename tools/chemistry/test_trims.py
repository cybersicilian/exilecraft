from copy import deepcopy
import unittest

from check import check


class Trims(unittest.TestCase):
    def setUp(self):
        self.bills = {"x:base": {"Fe": 5}, "x:template": {"C": 7},
                      "x:iron": {"Fe": 1}, "x:gold": {"Au": 2}}
        self.samples = {"x:iron": {"Fe": "6"}, "x:gold": {"Fe": "5", "Au": "2"}}
        row = {"type": "minecraft:smithing_trim", "template": {"item": "x:template"},
               "base": {"tag": "x:armor"}, "addition": {"tag": "x:coatings"}}
        self.snapshot = dict(items={k: list(v) for k, v in self.bills.items()},
                             recipes={"x:trim": row}, recipeCount=1, itemCount=4,
                             tags={"x:armor": ["x:base"], "x:coatings": ["x:iron", "x:gold"]},
                             remainders={}, trims={"x:trim": {"x:template": {"x:base": self.samples}}})

    def test_every_loaded_choice_requires_evidence(self):
        self.assertFalse(list(check(self.snapshot, self.bills)))
        for key in ("trims", "x:trim", "x:template", "x:base", "x:gold"):
            snapshot = deepcopy(self.snapshot)
            layer = snapshot
            for name in ("trims", "x:trim", "x:template", "x:base", "x:gold"):
                if name == key:
                    del layer[key]
                    break
                layer = layer[name]
            self.assertEqual(next(check(snapshot, self.bills))[2], "unsupported")

    def test_no_old_coating_or_template_credit(self):
        for sample in ({"Fe": "6", "Au": "2"}, {"Fe": "5", "Au": "2", "C": "1"},
                       {"Fe": "5"}, {"Fe": "5", "Au": "1"}, {}):
            self.samples["x:gold"] = sample
            self.assertEqual(next(check(self.snapshot, self.bills))[2], "unsupported")

    def test_missing_ingredients_and_unmodeled_returns(self):
        for key in self.bills:
            bills = self.bills.copy()
            del bills[key]
            self.assertIn(("x:trim", None, "missing", [key]), list(check(self.snapshot, bills)))
        self.snapshot["remainders"]["x:template"] = "x:iron"
        self.assertEqual(next(check(self.snapshot, self.bills))[2], "unsupported")
