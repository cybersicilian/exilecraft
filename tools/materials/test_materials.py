import copy
import json
import unittest
import tempfile
from pathlib import Path

import materials


class MaterialsTest(unittest.TestCase):
    def setUp(self):
        self.data = json.loads(materials.TABLE.read_text())
        self.design = materials.DESIGN.read_text()
        self.ores = json.loads(materials.ORE_TABLE.read_text())

    def test_current_inventory(self):
        self.assertEqual([], materials.validate(self.data, self.design, self.ores))

    def test_missing_material_and_ore_are_reported(self):
        self.data['materials'] = [r for r in self.data['materials'] if r['id'] != 'copper']
        self.data['ores'] = [r for r in self.data['ores'] if r['id'] != 'iron']
        errors = materials.validate(self.data, self.design, self.ores)
        self.assertIn('materials: missing copper', errors)
        self.assertIn('ore table: missing iron', errors)

    def test_duplicate_alloy_result_is_rejected(self):
        duplicate = copy.deepcopy(self.data['alloys'][0])
        duplicate['id'] = 'bronze'
        duplicate['recipe_id'] = 'example:other'
        self.data['alloys'].append(duplicate)
        self.assertTrue(any('duplicate result' in x for x in materials.validate(self.data, self.design, self.ores)))

    def test_duplicate_local_mixer_recipe_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            row = self.data['alloys'][0]
            for name in ('one', 'two'):
                path = root / 'example' / 'recipe' / 'mixing' / (name + '.json')
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(json.dumps(materials.recipe(row)))
            self.assertEqual(1, len(materials.duplicate_mixer_recipes(self.data, root)))

    def test_ratios_survive_emission(self):
        bronze = next(r for r in self.data['alloys'] if r['id'] == 'bronze')
        self.assertEqual(3, materials.recipe(bronze)['ingredients'].count({'tag': 'c:ingots/copper'}))
        self.assertEqual({'id': 'alloyed:bronze_ingot', 'count': 4}, materials.recipe(bronze)['results'][0])

    def test_every_tinkers_material_has_a_row_or_listing(self):
        errors, _, _ = materials.tinkers_coverage(self.data, materials.tinkers_materials())
        self.assertEqual([], errors)

    def test_changed_part_role_is_reported(self):
        self.data['tinkers_coverage']['part_signatures']['prismium_focus'] = 'tconstruct:head | exile_tinkers:bright'
        errors, _, _ = materials.tinkers_coverage(self.data, {'prismium_focus'})
        self.assertEqual(['tinkers material prismium_focus: part signature changed'], errors)

    def test_unlisted_tinkers_material_is_reported(self):
        errors, _, _ = materials.tinkers_coverage(self.data, {'mystery_metal'})
        self.assertEqual(['tinkers material mystery_metal: no materials row or coverage entry'], errors)


if __name__ == '__main__':
    unittest.main()
