"""Offline data contract for Fathom's Carcini (#3676); no Minecraft runtime required."""
import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / 'mods/exile-core/src/main/resources'


def read(path):
    return json.loads((CORE / path).read_text())


class CarciniContract(unittest.TestCase):
    def test_roster_and_equipment(self):
        roster = read('data/exile_core/exile/characters/species.json')['species']
        ids = [s['id'] for s in roster]
        self.assertEqual(len(ids), len(set(ids)))
        species = next(s for s in roster if s['id'] == 'crustfolk')
        self.assertEqual('holdfolk', species['culture'])
        verbs = species['effects']['verbs']
        self.assertIn('deep_gills', verbs)
        self.assertFalse(set(verbs) & {'bare_head', 'bare_chest', 'bare_legs', 'bare_feet'})
        attrs = {v['attribute']: v['amount'] for v in species['effects']['attributes']}
        self.assertGreater(attrs['minecraft:generic.armor'], 0)
        self.assertLess(attrs['minecraft:generic.movement_speed'], 0)
        others = [a['amount'] for s in roster if s['id'] != 'crustfolk'
                  for a in s['effects'].get('attributes', []) if a['attribute'] == 'minecraft:generic.scale']
        self.assertGreater(attrs['minecraft:generic.scale'], max(others))

    def test_naming_and_appearance_resources(self):
        names = read('data/exile_core/exile/naming/cultures/holdfolk.json')
        self.assertTrue(names['forms']['person'])
        self.assertTrue(names['corpora']['given'])
        self.assertTrue(names['parts']['given'])
        kit = read('assets/exile_core/exile_appearance/sleepers.json')
        self.assertIn('crustfolk', json.dumps(kit))
        folder = CORE / 'assets/exile_core/textures/entity/sleeper/body'
        for tone in ('abyss_shell', 'vent_shell'):
            for eyes in ('amber', 'red'):
                for sex in ('female', 'male'):
                    self.assertTrue((folder / f'{tone}_{eyes}_{sex}.png').is_file())


if __name__ == '__main__':
    unittest.main()
