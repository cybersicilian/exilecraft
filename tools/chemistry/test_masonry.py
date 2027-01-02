from fractions import Fraction
import json
import unittest

from balance import audit, vector
from masonry import CUTS, cuts
from stock import ASSETS, compile_stock


class Masonry(unittest.TestCase):
    def test_all_cuts(self):
        rows = json.loads(CUTS.read_text())["routes"]
        self.assertEqual(len(rows), 250)
        recipes = {str(i): {"type": "minecraft:stonecutting", "ingredient": {"item": src},
                            "result": {"id": dst, "count": n}}
                   for i, (src, dst, n) in enumerate(rows)}
        elements = json.loads((ASSETS / "makeup.json").read_text())["elements"]
        bills = {k: vector(v, elements.keys()) for k, v in compile_stock(ASSETS).items()}
        self.assertEqual(list(audit(recipes, bills, {}, {})), [])
        for symbol, n in bills["minecraft:waxed_copper_block"].items():
            self.assertEqual(bills["minecraft:waxed_cut_copper_slab"][symbol] * 8, n)

    def test_alternatives(self):
        bills = {"block": {"Si": 1}}
        routes = [("half", "piece", 2), ("block", "half", 2), ("block", "piece", 4)]
        self.assertFalse(cuts(bills, routes))
        self.assertEqual(bills["piece"], {"Si": Fraction(1, 4)})
        with self.assertRaisesRegex(ValueError, "unpaid"):
            cuts(bills, routes + [("block", "piece", 5)])
        self.assertTrue(cuts(bills, [("unknown", "piece", 1)]))
