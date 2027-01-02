from fractions import Fraction
import unittest

from balance import audit, expand, Unsupported


class Choices(unittest.TestCase):
    def setUp(self):
        self.bills = {"x:a": {"Fe": 2}, "x:b": {"Fe": 1, "Si": 2},
                      "x:c": {"Fe": 3, "Si": 1}, "x:cup": {"Fe": 3, "Cu": 1},
                      "x:result": {"Fe": Fraction(5, 2), "Si": 3}}
        self.tags = {"x:stock": ["x:a", "x:b", "x:c"]}
        self.row = {"type": "minecraft:crafting_shapeless",
                    "ingredients": [{"tag": "x:stock"}] * 6, "result": "x:result"}

    def test_matches_exhaustive_maxima(self):
        def maxima(**kwargs):
            worst = {}
            for branch in expand(self.row, self.tags, {"x:c": "x:cup"}, **kwargs):
                for element, value in branch.delta(self.bills).items():
                    worst[element] = max(worst.get(element, 0), Fraction(value))
            return worst
        self.assertEqual(maxima(), {"Fe": Fraction(5, 2), "Si": 3, "Cu": 6})
        self.assertEqual(maxima(audit_bills=self.bills), maxima())

    def test_missing_nonlimiting_alternative(self):
        self.tags["x:stock"].append("x:unknown")
        for value in (None, {}):
            if value is not None:
                self.bills["x:unknown"] = value
            self.assertEqual(list(audit({"r": self.row}, self.bills, self.tags, {})),
                             [("r", None, "missing", ["x:unknown"])])

    def test_large_recipe_does_not_bypass_derivation_limit(self):
        self.row["ingredients"] *= 2
        with self.assertRaisesRegex(Unsupported, "branch limit"):
            list(expand(self.row, self.tags, {}))
        self.row["result"] = {"id": "x:a", "count": 6}
        self.assertFalse(list(audit({"r": self.row}, self.bills, self.tags, {})))
        self.row["result"]["count"] = 7
        self.assertEqual(next(audit({"r": self.row}, self.bills, self.tags, {}))[3], {"Fe": "2"})

    def test_simultaneous_rare_drops(self):
        row = {"type": "create:crushing", "ingredients": [{"item": "x:a", "count": 16}],
               "results": [{"item": "x:a", "chance": 0.001}] * 16}
        self.assertFalse(list(audit({"r": row}, self.bills, {}, {})))
        row["results"].append({"item": "x:b", "chance": 0.001})
        self.assertEqual(next(audit({"r": row}, self.bills, {}, {}))[3], {"Fe": "1", "Si": "2"})
