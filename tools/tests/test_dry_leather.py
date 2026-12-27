"""Dry Leather across the rack, Tinkers, gear and storage (#3719). No game required."""
import json
import unittest
from collections import Counter
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / 'mods/exile-core/src/main/resources/data'
TINKERS = ROOT / 'mods/exile-tinkers/src/main/resources'
DATA = TINKERS / 'data/exile_tinkers'
PACKS = ROOT / 'datapacks/exile-progression/data/sophisticatedbackpacks/recipe'
DRY = {'item': 'exile_core:dry_leather'}
SOFT = {'item': 'minecraft:leather'}
MATERIAL = 'exile_tinkers:dry_leather'


def read(path):
    return json.loads(path.read_text())


def ingredients(recipe):
    if 'pattern' in recipe:
        return [recipe['key'][k] for k in ''.join(recipe['pattern']) if k != ' ']
    return recipe['ingredients']


class DryLeather(unittest.TestCase):
    def test_two_grades_share_stock_but_have_distinct_materials(self):
        self.assertIn(DRY['item'], read(CORE / 'c/tags/item/leathers.json')['values'])
        self.assertIn('#c:leathers', read(DATA / 'tags/item/carving_stock/hide.json')['values'])
        self.assertIn('tconstruct:tools/materials/leather',
                      read(DATA / 'exile/recipe_rules/dry_leather.json')['remove'])
        for name, material, ingredient in [
            ('dry', MATERIAL, DRY),
            ('soft', 'tconstruct:leather', {'type': 'neoforge:difference',
                                             'base': {'tag': 'c:leathers'}, 'subtracted': DRY}),
        ]:
            recipe = read(DATA / f'recipe/tools/materials/{name}_leather.json')
            self.assertEqual((recipe['type'], recipe['material'], recipe['ingredient']),
                             ('tconstruct:material', material, ingredient))
            self.assertEqual((recipe['needed'], recipe['value']), (1, 1))

    def test_lining_and_cut_parts(self):
        materials = DATA / 'tinkering/materials'
        self.assertTrue(read(materials / 'definition/dry_leather.json')['craftable'])
        stats = read(materials / 'stats/dry_leather.json')['stats']
        self.assertIn('tconstruct:cuirass', stats)
        for part, stat in [('tool_binding', 'binding'), ('bowstring', 'bowstring'),
                           ('maille', 'maille'), ('laces', 'laces')]:
            self.assertIn('tconstruct:' + stat, stats)
            self.assertIn('cut', read(DATA / f'exile/knapping/{part}.json')['media'])
        traits = read(materials / 'traits/dry_leather.json')
        for stat, retained in [('tconstruct:cuirass', 'tanned'), ('tconstruct:laces', 'rugged')]:
            active = traits['perStat'].get(stat, traits['default'])
            names = {t['name']: t['level'] for t in active}
            self.assertEqual(names['tconstruct:' + retained], 1)
            self.assertEqual(names['tconstruct:reinforced'], 1)
        resists = read(DATA / 'exile_tinkers/material_resists/pack.json')
        self.assertEqual(resists[MATERIAL], resists['tconstruct:leather'])

    def test_storage_costs_and_gates(self):
        for name, count, iron, string in [('backpack', 2, 2, 2), ('upgrade_base', 1, 4, 4)]:
            recipe = read(PACKS / (name + '.json'))
            need = Counter({'exile_core:dry_leather': count, 'c:ingots/iron': iron, 'c:strings': string})
            if name == 'backpack':
                need['exile_frontier:tuned_core'] = 1
                self.assertEqual(recipe['type'], 'sophisticatedbackpacks:basic_backpack')
            self.assertEqual(Counter(next(iter(v.values())) for v in ingredients(recipe)), need)
            self.assertIn({'type': 'sophisticatedcore:item_enabled', 'itemRegistryName': recipe['result']['id']},
                          recipe['neoforge:conditions'])

    def test_structured_and_flexible_gear(self):
        root = CORE / 'exile_core/recipe'
        self.assertEqual(read(root / 'drying/dry_leather.json')['input'], SOFT)
        for part, count in [('saddle', 3), ('tackle_belt', 2), ('casting_glove', 2),
                            ('trinket/flank_bracer', 1), ('gadget/powder_harness', 2),
                            ('dry_leather_cordage', 1)]:
            self.assertEqual(ingredients(read(root / (part + '.json'))).count(DRY), count, part)
        for part in ['bellows', 'clothes/gloves', 'dyed_leather/red']:
            self.assertIn(SOFT, ingredients(read(root / (part + '.json'))), part)
        for part in ['belt', 'shoes']:
            self.assertIn({'tag': 'c:leathers'}, ingredients(read(root / f'clothes/{part}.json')))

    def test_installed_travelers_recipes_and_layers(self):
        jar = next((ROOT / 'pack-run/client/mods').glob('NeoTinkers*.jar'), None)
        if not jar:
            self.skipTest('Requires local NeoTinkers pack')
        texture = read(TINKERS / 'assets/exile_tinkers/tinkering/materials/dry_leather.json')['texture']
        with ZipFile(jar) as z:
            prefix = 'data/tconstruct/recipe/tools/'
            self.assertEqual(json.loads(z.read(prefix + 'materials/leather.json'))['ingredient'],
                             {'tag': 'c:leathers'})
            for name in ['goggles', 'chestplate', 'pants', 'boots', 'shield']:
                recipe = json.loads(z.read(prefix + f'armor/travelers/{name}.json'))
                self.assertEqual(recipe['parts'][1], recipe['key']['l'])
                self.assertEqual(recipe['parts'][1]['material']['stat_type'], 'tconstruct:cuirass')
                layer = 'vest' if name == 'chestplate' else name
                self.assertIn(f'assets/tconstruct/textures/item/tool/armor/travelers/{layer}/'
                              f'cuirass_{texture.replace(":", "_")}.png', z.namelist())


if __name__ == '__main__':
    unittest.main()
