from fractions import Fraction
import json
import unittest
from balance import audit
from finishes import SOURCE
from stock import ASSETS, compile_stock


class Finishes(unittest.TestCase):
    def test_equivalence(self):
        recipes = {"example": {"type": "chipped:workbench", "ingredients": [
            {"tag": "x:glass"}, {"tag": "x:stone"}]}}
        tags = {"x:glass": ["x:one", "x:two"], "x:stone": ["x:three", "x:four"]}
        bills = {k: {"Si": n} for k, n in zip(("x:one", "x:two", "x:three", "x:four"), (1, 1, 2, 2))}
        self.assertFalse(list(audit(recipes, bills, tags, {})))
        for n in (1, 3):
            bills["x:four"] = {"Si": n}
            self.assertEqual(next(audit(recipes, bills, tags, {}))[2], "unbalanced")
        del bills["x:four"]
        self.assertEqual(next(audit(recipes, bills, tags, {}))[2], "missing")
        self.assertEqual(next(audit(recipes, bills, {}, {}))[2], "unsupported")

    def test_capture(self):
        bills = compile_stock(ASSETS)
        groups = json.loads(SOURCE.read_text())["groups"]
        symbols = json.loads((ASSETS / "makeup.json").read_text())["items"]
        for base, members in groups.items():
            if base not in bills:
                continue
            for member in members:
                self.assertEqual(bills[base], bills[member], member)
                self.assertEqual(set(symbols[member].split()), set(bills[member]), member)
        self.assertEqual(bills["chipped:stone_mini_tiles"], bills["minecraft:stone"])
        self.assertEqual(Fraction(bills["minecraft:blue_ice"]["O"]), 81000)
