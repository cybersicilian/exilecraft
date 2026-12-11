"""Run: python3 -m unittest discover -s tools/textures -p test_anim_thin.py"""
import math
import unittest

from anim_thin import TOLERANCE, thin_file


def baked(fn, n=80, step=0.05):
    return {f"{i * step:g}": fn(i * step) for i in range(n + 1)}


class ThinTest(unittest.TestCase):
    def anim(self, **channels):
        return {"format_version": "1.8.0", "animations": {"a": {"bones": {"b": channels}}}}

    def test_straight_line_keeps_ends(self):
        data = self.anim(rotation=baked(lambda t: [t * 10, 0.0, -t]))
        before, after, breaches = thin_file(data)
        self.assertEqual(after, 2)
        self.assertEqual(list(data["animations"]["a"]["bones"]["b"]["rotation"]), ["0", "4"])
        self.assertEqual(breaches, [])

    def test_curve_within_tolerance(self):
        data = self.anim(rotation=baked(lambda t: [30 * math.sin(t * 3), 0.0, 0.0]),
                         position=baked(lambda t: [0.0, math.cos(t * 2), 0.0]))
        before, after, breaches = thin_file(data)
        self.assertLess(after, before)
        self.assertEqual(breaches, [])

    def test_eased_channel_untouched(self):
        eased = {"0": {"vector": [0, 0, 0], "easing": "easeInSine"}, "0.5": [1, 1, 1], "1": [2, 2, 2]}
        data = self.anim(rotation=dict(eased))
        thin_file(data)
        self.assertEqual(data["animations"]["a"]["bones"]["b"]["rotation"], eased)

    def test_tolerances_named(self):
        self.assertEqual(set(TOLERANCE), {"rotation", "position", "scale"})


if __name__ == "__main__":
    unittest.main()
