import unittest
from fractions import Fraction
from stock import ASSETS, compile_stock


class Pottery(unittest.TestCase):
    def test_paid_voxels_and_firing(self):
        rows = compile_stock(ASSETS)
        ball = rows["minecraft:clay_ball"]
        for piece, units in [("bricks", 4), ("roof_shingles", Fraction(3, 4))]:
            raw = rows["exile_core:unfired_" + piece]
            self.assertEqual({s: Fraction(n) * units for s, n in ball.items()},
                             {s: Fraction(n) for s, n in raw.items()})
        fired = rows["exile_core:roof_shingles"]
        raw = rows["exile_core:unfired_roof_shingles"]
        self.assertNotIn("H", fired)
        self.assertEqual(Fraction(raw["O"]) - Fraction(fired["O"]), Fraction(raw["H"]) / 2)
        if "exile_core:kiln_bricks" in rows:
            for symbol, n in rows["exile_core:kiln_bricks"].items():
                self.assertEqual(4 * Fraction(n), Fraction(rows["exile_core:unfired_bricks"][symbol])
                                 + 2 * Fraction(fired.get(symbol, 0)))
            self.assertNotIn("H", rows["exile_core:firebricks"])


if __name__ == "__main__":
    unittest.main()
