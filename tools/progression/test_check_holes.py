import contextlib
import io
import unittest
from types import SimpleNamespace
from unittest.mock import patch

import check_holes


class HoleRegistryContextTest(unittest.TestCase):
    def audit(self, recipe):
        world = SimpleNamespace(
            items={'test:result', 'test:input'}, recipes={'test:recipe': recipe},
            touched={'test:recipe'}, resolve=lambda tag: set(), cut={}, nsfam={'test': 'test'},
            tags={}, fluid_transfer={}, touched_transfer=set(), enabled=lambda recipe: True,
            merged={}, unified=set(),
        )
        output = io.StringIO()
        with patch.object(check_holes.world, 'load', return_value=world), \
             patch.object(check_holes, 'loot_tables', return_value={}), \
             patch('builtins.open', create=True) as output_file:
            check_holes.main(['--out', 'report'])
        return output_file.return_value.write.call_args.args[0]

    def test_material_selector_and_stack_components_are_not_items(self):
        report = self.audit({
            'type': 'tconstruct:crafting_shaped_materials',
            'key': {'m': {'type': 'tconstruct:material', 'match': {'item': 'test:input'},
                          'material': {'type': 'mantle:tag', 'tag': 'exile_tinkers:anvil_metals'}}},
            'result': {'id': 'test:result', 'components': {'tconstruct:materials': [
                {'id': 'exile_tinkers:reach_foci/example'}]}},
        })
        self.assertEqual(report, '\n')

    def test_item_match_and_regular_item_tags_still_report_holes(self):
        report = self.audit({
            'key': {'m': {'type': 'tconstruct:material', 'match': {'item': 'test:missing'},
                          'material': {'type': 'mantle:tag', 'tag': 'exile_tinkers:anvil_metals'}},
                    's': {'tag': 'test:empty'}},
            'result': {'id': 'test:missing_result'},
        })
        self.assertIn('missing-item test:recipe names test:missing', report)
        self.assertIn('missing-item test:recipe makes test:missing_result', report)
        self.assertIn('empty-tag test:recipe needs #test:empty', report)
        self.assertNotIn('anvil_metals', report)


if __name__ == '__main__':
    unittest.main()
