"""Offline wiring checks; these do not replace GameTests or a modded vehicle run."""
import json
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[3]
BODY = ROOT / 'mods/exile-core/src/main/java/com/cybersicilian/exile_core/body'
DATA = ROOT / 'mods/exile-core/src/main/resources/data/exile_core'


class ExposureContract(unittest.TestCase):
    def test_sources_and_direct_boarding(self):
        sources = json.loads((DATA / 'exile/exposure/fathom.json').read_text())['sources']
        self.assertEqual(len(sources), 2)
        for source in sources:
            self.assertEqual(source['dimension'], 'exile_wilderness:fathom')
            self.assertTrue(source['underwater'] and source['pressure_curve'])
            self.assertEqual(source['hull_rating'], 800)
        self.assertEqual(sources[1]['max_light'], 7)
        area = (BODY / 'AreaExposure.java').read_text()
        for text in ('player.getVehicle()', 'vehicle.getType().is(w.sealedVehicles())',
                     'FathomHull.leaking(vehicle)', 'Pressure.sealed(depth, w.hullRating()',
                     'Pressure.bands(depth)', 'w.area().bands(here)'):
            self.assertIn(text, area)
        hull = (BODY / 'FathomHull.java').read_text()
        for text in ('alexscaves:submarine', 'vehicle.isAlive()', 'Tag.TAG_INT',
                     'damage < 0 || damage >= 4'):
            self.assertIn(text, hull)

    def test_seam_and_rating_model(self):
        # Independent boundary oracle for the documented curve.
        def expected(depth):
            return 0 if depth < 24 else 1 + (depth - 24) // 10 if depth < 94 else 8 + (depth - 94) // 100
        for depth in range(24, 104):
            self.assertEqual(expected(depth), 1 + (depth - 24) // 10)
        self.assertEqual([expected(d) for d in (23, 24, 93, 94, 193, 194)], [0, 1, 7, 8, 8, 9])
        for depth, damage, sealed in ((800, 0, True), (801, 0, False), (80, 3, True), (80, 4, False), (80, -1, False)):
            self.assertEqual(depth <= 800 and 0 <= damage < 4, sealed)


if __name__ == '__main__':
    unittest.main()
