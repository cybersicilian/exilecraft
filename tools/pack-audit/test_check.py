import json
import unittest
import tempfile
from pathlib import Path
from check import MANIFEST, family_gaps, index_gaps, local_tag_gaps, mod_gaps

class AuditTests(unittest.TestCase):
    def test_metal_foils_and_springs_are_required_and_proved(self):
        families = json.loads(MANIFEST.read_text())['families']
        expected = {
            'foil': 'copper tin zinc lead silver gold iron bronze brass steel nickel platinum electrum aluminum',
            'spring': 'copper iron bronze brass steel nickel electrum aluminum',
        }
        for form, metals in expected.items():
            found = set()
            for name in ('metal', 'metal_fittings'):
                family = families[name]
                for metal, row in family['variants'].items():
                    if form in row.get('required', family['required']):
                        found.add(metal)
                        self.assertEqual(row['members'][form], {
                            'item': f'exile_core:{metal}_{form}', 'tags': [f'c:{form}s/{metal}']})
            self.assertEqual(found, set(metals.split()))

        data = {'version': 1, 'families': {name: families[name] for name in ('metal', 'metal_fittings')}}
        del families['metal']['variants']['tin']['members']['foil']
        del families['metal_fittings']['variants']['nickel']['members']['spring']
        families['metal']['variants']['cast_iron']['members']['spring'] = {'item': 'x:cast_iron_spring'}
        self.assertCountEqual(family_gaps(data), [
            'metal/tin: unlisted foil', 'metal_fittings/nickel: unlisted spring', 'metal/cast_iron: unexpected spring'])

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

    def test_cut_open_and_non_item_proofs(self):
        wood = {'required': ['log', 'boat', 'handle', 'rule'], 'variants': {'x': {'members': {
            'log': {'item': 'x:log'}, 'boat': {'cut': 'no water'}, 'handle': {'data': 'tinkering/x:wood'},
            'rule': {'open': '#7'}}}}}
        opened = {}
        self.assertEqual(family_gaps({'version': 1, 'families': {'wood': wood}}, opened), [])
        self.assertEqual(opened, {'#7': ['wood/x/rule']})
        members = wood['variants']['x']['members']
        members['boat'], members['rule'] = {'cut': ' '}, {'open': 'soon'}
        self.assertEqual(family_gaps({'version': 1, 'families': {'wood': wood}}),
                         ['wood/x/boat: cut without a reason', 'wood/x/rule: open without an issue (#N)'])
        members['boat'], members['rule'] = {'note': 'no proof'}, {'source': 'no/such/file'}
        self.assertEqual(family_gaps({'version': 1, 'families': {'wood': wood}}),
                         ['wood/x: unlisted boat', 'wood/x/rule: missing source no/such/file'])

    def test_whole_variant_or_family_decided(self):
        data = {'version': 1, 'families': {
            'grain': {'required': ['flour'], 'variants': {'rye': {'cut': 'no such crop', 'members': {}}}},
            'brew': {'required': ['splash'], 'open': '#9', 'variants': {}}}}
        opened = {}
        self.assertEqual(family_gaps(data, opened), [])
        self.assertEqual(opened, {'#9': ['brew']})

    def test_index_proves_items_data_and_recipes(self):
        class Index:
            items, hidden, data, recipes = {'x:log', 'x:hid'}, {'x:hid'}, {'tinkering/x:wood'}, set()
        data = {'families': {'wood': {'variants': {'x': {'members': {
            'log': {'item': 'x:log'}, 'gone': {'item': 'x:gone'}, 'hid': {'item': 'x:hid'},
            'ec': {'item': 'everycomp:hc/x/x_chair'}, 'handle': {'data': 'tinkering/x:wood'},
            'cast': {'recipe': 'x:cast'}}}}}}}
        self.assertEqual(index_gaps(data, Index()), ['wood/x/gone: x:gone is not in the pack',
                                                    'wood/x/hid: x:hid is hidden from players',
                                                    'wood/x/cast: recipe x:cast is not in the pack'])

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
        self.assertEqual(mod_gaps({'chipped', 'sophisticated-backpacks', 'jei'}), [])  # JEI is the Ledger's hidden plugin source (#1758)
        self.assertEqual(mod_gaps({'emi', 'jei'}), ['recipe viewer: forbidden system emi'])

if __name__ == '__main__':
    unittest.main()
