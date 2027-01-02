import json
import unittest
from fractions import Fraction
from stock import ASSETS, compile_stock
from substances import formulas


class Substances(unittest.TestCase):
    def test_invalid_dependencies(self):
        for graph in ({"x": [["x", 1]]}, {"x": [["unknown", 2]]}, {"x": [["h", 0]]}):
            with self.assertRaises(ValueError):
                formulas({"h": "H"}, graph)

    def test_registered_forms(self):
        t = json.loads((ASSETS / "makeup.json").read_text())
        bills = compile_stock(ASSETS)
        for key, symbols in t["items"].items():
            if not key.startswith("chemlib:"):
                continue
            expected = set(symbols.split())
            if key.endswith("_bucket"):
                expected.add("Fe")
            self.assertEqual(set(bills[key]), expected, key)
        self.assertEqual(bills["chemlib:kaolinite"], {"Al": "2", "Si": "2", "O": "9", "H": "4"})
        self.assertEqual(bills["chemlib:iron_dust"], bills["minecraft:iron_ingot"])
        self.assertEqual(bills["chemlib:argon_lamp_block"]["Ar"], "5")
        for key, row in bills.items():
            if key.startswith("chemlib:") and key.endswith("_nugget"):
                stock = key.removesuffix("_nugget") + "_ingot"
                for symbol, n in row.items():
                    self.assertEqual(Fraction(n)*9, Fraction(bills[stock][symbol]), key)
