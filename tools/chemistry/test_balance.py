from fractions import Fraction
import unittest
from balance import audit, Outcome, vector
from check import check
from derive import solve


class Conservation(unittest.TestCase):
    def setUp(self):
        self.bills = {"a:i": {"Fe": 1}, "a:n": {"Fe": Fraction(1, 9)}, "a:cup": {"Cu": 3},
                      "a:full": {"Cu": 3, "Fe": 1}, "fluid/a:melt": {"Fe": Fraction(1, 90)}}
        self.row = {"type": "minecraft:crafting_shapeless", "ingredients": [{"item": "a:i"}],
                    "result": {"id": "a:n", "count": 9}}

    def errors(self, row, tags=None):
        return list(audit({"test": row}, self.bills, tags or {}, {"a:full": "a:cup"}))

    def test_grid(self):
        self.assertFalse(self.errors(self.row))
        self.row.update(type="minecraft:crafting_shaped", pattern=["NNN"] * 3, key={"N": {"item": "a:n"}},
                        result={"id": "a:i"})
        del self.row["ingredients"]
        self.assertFalse(self.errors(self.row))
        self.row["pattern"].pop()
        self.assertEqual(self.errors(self.row)[0][-1], {"Fe": "1/3"})

    def test_alternatives_and_remainders(self):
        self.row["ingredients"] = [{"tag": "a:stock"}]
        errors = self.errors(self.row, {"a:stock": ["a:full", "a:i", "a:n"]})
        self.assertEqual(errors, [("test", 2, "unbalanced", {"Fe": "8/9"})])
        self.assertEqual(self.errors(self.row)[0][2], "unsupported")

    def test_fluids_byproducts(self):
        row = {"type": "create:mixing", "ingredients": [{"fluid": "a:melt", "amount": 90}],
               "results": [{"item": {"id": "a:i"}}, {"item": "a:n", "chance": 0.25}]}
        self.assertEqual(self.errors(row), [("test", 1, "unbalanced", {"Fe": "1/9"})])
        row["results"].pop()
        self.assertFalse(self.errors(row))

    def test_catalysts_and_waste(self):
        row = {"type": "create:deploying", "ingredients": ["a:i", "a:cup"],
               "keep_held_item": True, "results": ["a:i"]}
        self.assertFalse(self.errors(row))
        row["ingredients"][1] = "a:unknown"
        self.assertEqual(self.errors(row)[0][2], "missing")
        self.assertFalse(Outcome({"a:i": 1}, {"a:n": 8}, {}, {}, {"a:n": 1}).delta(self.bills))

    def test_missing_unknown_and_loss(self):
        for change in ({"type": "unknown:decomposition"}, {"residue": "a:n"},
                       {"result": {"id": "a:i", "components": {}}}, {"ingredients": []}):
            self.assertEqual(self.errors(dict(self.row, **change))[0][2], "unsupported")
        self.assertFalse(self.errors(dict(self.row, result="a:n")))
        self.assertEqual(self.errors(dict(self.row, result="a:cup"))[0][-1], {"Cu": "3"})
        self.assertFalse(Outcome({"a:i": 1}, {"a:n": 1}, {}, {}, {"a:n": 3}).delta(self.bills))
        self.assertEqual(Outcome({"a:i": 1}, {"a:n": 7}, {}, {}, {"a:n": 3}).delta(self.bills), {"Fe": "1/9"})
        for value in (0, True, -1, 0.1, "0/9"):
            with self.assertRaises(ValueError):
                vector({"Fe": value}, {"Fe"})

    def test_derive_and_conflict(self):
        snap = dict(items={"a:n": ["Fe"]}, recipes={"a:r": self.row}, tags={}, remainders={})
        anchor = {"a:i": {"Fe": 1}}
        bills, _, errors = solve(snap, anchor)
        self.assertFalse(errors)
        self.assertEqual(bills["a:n"], {"Fe": Fraction(1, 9)})
        snap["recipes"]["a:other"] = dict(self.row, result="a:n")
        bills, _, errors = solve(snap, anchor)
        self.assertEqual(len(errors), 2)
        self.assertNotIn("a:n", bills)

    def test_snapshot(self):
        snap = dict(items={"a:i": ["Fe"], "a:n": ["Fe"]}, recipes={"a:r": self.row},
                    itemCount=2, recipeCount=1, tags={}, remainders={})
        self.assertFalse(list(check(snap, self.bills)))
        snap["items"]["dynamic:thing"] = ["C"]
        with self.assertRaises(ValueError):
            list(check(snap, self.bills))
        snap["itemCount"] += 1
        self.assertEqual(list(check(snap, self.bills))[0][2], "unquantified")


if __name__ == "__main__":
    unittest.main()
