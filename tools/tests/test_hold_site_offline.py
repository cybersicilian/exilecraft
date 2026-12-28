"""Offline model checks for HoldSite; Java/JUnit and worldgen still need a JVM run."""
import math
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
SOURCE = (ROOT / 'libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/sea/HoldSite.java').read_text()
BREATHERS = (ROOT / 'libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/sea/WaterBreathers.java').read_text()

class HoldSiteModel(unittest.TestCase):
    def test_grid_permutation_and_seeds(self):
        self.assertIn('(start + i * 31) % COUNT', SOURCE)
        count = 65 * 65
        self.assertEqual(math.gcd(31, count), 1)
        for seed in (0, 1, 42, -1, 2**63 - 1):
            bits = seed & ((1 << 64) - 1)
            mixed = bits ^ (bits >> 32)
            signed = mixed if mixed < (1 << 63) else mixed - (1 << 64)
            start = signed % count
            order = [(start + i * 31) % count for i in range(count)]
            self.assertEqual(len(set(order)), count)
            self.assertEqual(order, [(start + i * 31) % count for i in range(count)])
        self.assertNotEqual(0 % count, 1 % count)

    def test_eligibility_is_fail_closed(self):
        self.assertEqual(re.findall(r'"([a-z_]+)"\.equals\(species\)', BREATHERS), ['tidekin', 'crustfolk'])
        self.assertNotIn('mantlefolk', BREATHERS)

    def test_survey_requires_all_footprint_samples(self):
        self.assertIn('high - low > MAX_SLOPE', SOURCE)
        self.assertIn('Double.isFinite(floor)', SOURCE)
        self.assertIn('return Optional.empty()', SOURCE)
        points = [(dx, dz) for dx in (-24, 0, 24) for dz in (-24, 0, 24)]
        def viable(samples):
            centre = samples[(0, 0)]
            values = [samples[p] for p in points]
            return (all(math.isfinite(v) and -469 <= v <= -100 for v in values)
                    and max(values) - min(values) <= 20)
        good = dict.fromkeys(points, -300)
        self.assertTrue(viable(good))
        for invalid in (float('nan'), 0, -1000, -321):
            bad = good | {(24, 24): invalid}
            self.assertFalse(viable(bad))
        self.assertFalse(viable(good | {(-24, -24): -312, (24, 24): -288}))

if __name__ == '__main__':
    unittest.main()
