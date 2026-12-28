"""Offline data and integration contract checks; Java and gameplay still need their own tests."""
import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
DATA = ROOT / 'mods/exile-core/src/main/resources/data/exile_core'
JAVA = ROOT / 'mods/exile-core/src/main/java/com/cybersicilian/exile_core/body'


class PressureDataTest(unittest.TestCase):
    def test_sources_are_separate_from_the_overworld_deep(self):
        fathom = json.loads((DATA / 'exile/exposure/fathom.json').read_text())['sources']
        deep = [s for s in json.loads((DATA / 'exile/exposure/core.json').read_text())['sources']
                if s.get('biomes') == '#exile_core:exposure/the_deep']
        self.assertEqual(len(fathom), 2)
        self.assertEqual(len(deep), 2)
        for new, old in zip(fathom, deep):
            for key in ('min_depth', 'band', 'underwater', 'breath', 'amount', 'max_light'):
                self.assertEqual(new.get(key), old.get(key), key)
            self.assertEqual(new['dimension'], 'exile_wilderness:fathom')
            self.assertTrue(new['pressure_curve'])
            self.assertEqual(new['hull_rating'], 800)
            self.assertEqual(new['sealed_vehicles'], '#exile_core:fathom_hulls_800')
            self.assertNotIn('pressure_curve', old)

    def test_rating_tag_is_optional_and_does_not_include_boats(self):
        tag = json.loads((DATA / 'tags/entity_type/fathom_hulls_800.json').read_text())
        self.assertEqual(tag['values'], [{'id': 'alexscaves:submarine', 'required': False}])
        self.assertFalse(tag['replace'])

    def test_exposure_and_sounding_use_the_curve_and_recovery_is_preserved(self):
        area = (JAVA / 'AreaExposure.java').read_text()
        source = (JAVA / 'SicknessSources.java').read_text()
        self.assertIn('Pressure.bands(depth)', area)
        self.assertIn('Pressure.sealed(depth, w.hullRating(), FathomHull.leaking(vehicle))', area)
        self.assertIn('w.area().bands(here)', area)
        self.assertIn('AreaExposure.breathe(player, s, bands)', source)
        self.assertIn('sicknesses.airOut(1, ExileBody.cfg(), topped)', source)
        self.assertIn('AreaExposure.hullWarning(player, s.where())', source)


if __name__ == '__main__':
    unittest.main()
