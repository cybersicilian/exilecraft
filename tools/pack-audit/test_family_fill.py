import json
import tempfile
import unittest
from pathlib import Path

from family_fill import Index, fill


def index(items, tags=None, hidden=(), other=(), recipes=()):
    folder = Path(tempfile.mkdtemp())
    (folder / 'pack.json').write_text(json.dumps({'items': items, 'tags': tags or {}, 'other_data': list(other),
                                                  'recipes': {r: {} for r in recipes}}))
    (folder / 'hidden.json').write_text(json.dumps({'values': list(hidden)}))
    return Index(folder, folder / 'hidden.json')


class FillTests(unittest.TestCase):
    def test_metal_fittings_keep_tag_proofs_and_respect_variant_requirements(self):
        idx = index(['exile_core:tin_foil', 'x:tin_spring', 'exile_core:nickel_spring'], tags={
            'c:item/foils/tin': ['exile_core:tin_foil'], 'c:item/springs/nickel': ['exile_core:nickel_spring']})
        tin = {'required': ['foil'], 'members': {}}
        nickel = {'members': {}}
        data = {'families': {'metal': {'required': ['foil', 'spring'], 'variants': {'tin': tin}},
                             'metal_fittings': {'required': ['spring'], 'variants': {'nickel': nickel}}}}
        self.assertEqual(len(fill(data, idx)), 2)
        self.assertEqual(tin['members'], {'foil': {'item': 'exile_core:tin_foil', 'tags': ['c:foils/tin']}})
        self.assertEqual(nickel['members'], {'spring': {'item': 'exile_core:nickel_spring', 'tags': ['c:springs/nickel']}})
        self.assertEqual(fill(data, idx), [])

    def test_plainest_shown_item_wins_and_listed_members_stay(self):
        idx = index(['minecraft:oak_log', 'minecraft:dark_oak_log', 'a:zinc_ore', 'a:deepslate_zinc_ore', 'b:zinc_ore'],
                    tags={'c:item/ores/zinc': ['a:deepslate_zinc_ore', 'a:zinc_ore']}, hidden=['b:zinc_ore'])
        data = {'families': {
            'wood': {'required': ['log', 'planks'], 'variants': {'oak': {'members': {'planks': {'cut': 'kept'}}}}},
            'metal': {'required': ['ore'], 'variants': {'zinc': {'members': {}}}}}}
        fill(data, idx)
        self.assertEqual(data['families']['wood']['variants']['oak']['members'],
                         {'log': {'item': 'minecraft:oak_log'}, 'planks': {'cut': 'kept'}})
        self.assertEqual(data['families']['metal']['variants']['zinc']['members']['ore'],
                         {'item': 'a:zinc_ore', 'tags': ['c:ores/zinc']})

    def test_every_compat_only_for_a_modded_wood_with_planks(self):
        idx = index(['exile_wilderness:redwood_planks', 'exile_wilderness:rubber_log'])
        data = {'families': {'wood': {'required': ['planks', 'handcrafted'], 'variants': {
            'redwood': {'members': {}}, 'rubber': {'members': {}}}}}}
        fill(data, idx)
        wood = data['families']['wood']['variants']
        self.assertEqual(wood['redwood']['members']['handcrafted'],
                         {'item': 'everycomp:hc/exile_wilderness/redwood_chair'})
        self.assertNotIn('handcrafted', wood['rubber']['members'])

    def test_data_and_recipe_members(self):
        idx = index([], other=['tinkering/tconstruct:materials/definition/tin'],
                    recipes=['tconstruct:smeltery/casting/metal/tin/ingot_gold_cast'])
        data = {'families': {'metal': {'required': ['tinkers_material', 'casts'], 'variants': {'tin': {'members': {}}}}}}
        fill(data, idx)
        self.assertEqual(data['families']['metal']['variants']['tin']['members'], {
            'tinkers_material': {'data': 'tinkering/tconstruct:materials/definition/tin'},
            'casts': {'recipe': 'tconstruct:smeltery/casting/metal/tin/ingot_gold_cast'}})


if __name__ == '__main__':
    unittest.main()
