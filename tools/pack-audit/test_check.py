import unittest
import tempfile
from pathlib import Path
from check import family_gaps, local_tag_gaps, mod_gaps

class AuditTests(unittest.TestCase):
    def test_missing_member_and_invalid_entry(self):
        data = {'version': 1, 'families': {'wood': {'required': ['log', 'plank'],
                'variants': {'x': {'members': {'log': {'item': 'x:log'}}}}}}}
        self.assertEqual(family_gaps(data), ['wood/x: unlisted plank'])
        data['families']['wood']['variants']['x']['members']['plank'] = {'item': 'x:plank'}
        self.assertEqual(family_gaps(data), [])

    def test_variant_required_replaces_the_familys(self):
        data = {'version': 1, 'families': {'wood': {'required': ['log', 'plank', 'boat'], 'variants': {
            'pack': {'required': ['plank'], 'members': {'plank': {'item': 'p:plank'}}}}}}}
        self.assertEqual(family_gaps(data), [])  # a pack wood without a log or boat is not a gap
        data['families']['wood']['variants']['pack']['members']['log'] = {'item': 'p:log'}
        self.assertEqual(family_gaps(data), ['wood/pack: unexpected log'])
        data['families']['wood']['variants']['pack'] = {'required': ['plank', 'raft'], 'members': {'plank': {'item': 'p:plank'}}}
        self.assertEqual(family_gaps(data), ['wood/pack: required raft is not a wood member'])

    def test_local_nested_tag_detects_missing_member(self):
        data = {'families': {'wood': {'variants': {'redwood': {'members': {
            'log': {'item': 'exile_wilderness:redwood_log', 'tags': ['minecraft:logs_that_burn']}}}}}}}
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            folder = root / 'mods/wild/src/main/resources/data/minecraft/tags/item'
            folder.mkdir(parents=True)
            tag = folder / 'logs_that_burn.json'
            tag.write_text('{"values": ["exile_wilderness:redwood_log"]}')
            self.assertEqual(local_tag_gaps(data, root), [])
            tag.write_text('{"values": []}')
            self.assertEqual(len(local_tag_gaps(data, root)), 1)

    def test_conflicts_and_approved_choices(self):
        self.assertEqual(mod_gaps({'chipped', 'sophisticated-backpacks', 'emi'}), [])
        self.assertEqual(mod_gaps({'emi', 'jei'}), [])  # JEI is EMI's hidden plugin source (#338)
        self.assertEqual(mod_gaps({'emi', 'rei'}), ['recipe viewer: forbidden system rei'])

if __name__ == '__main__':
    unittest.main()
