import io
import json
import tempfile
import unittest
import zipfile
from unittest.mock import patch

import resources


class ResourceComparisonTest(unittest.TestCase):
    def test_missing_item_is_reported_separately_from_block(self):
        jar = io.BytesIO()
        with zipfile.ZipFile(jar, 'w') as z:
            z.writestr('assets/exile_core/blockstates/lost.json', '{"variants":{}}')
            z.writestr('assets/exile_core/models/item/lost.json', '{"parent":"minecraft:item/generated"}')
            z.writestr('assets/exile_core/models/item/kept.json', '{}')
        with tempfile.NamedTemporaryFile() as f:
            with zipfile.ZipFile(f, 'w') as z:
                z.writestr('overrides/mods/exile_core.jar', jar.getvalue())
            f.flush()
            with patch('resources.subprocess.check_output', return_value='mods/exile-core/src/main/resources/assets/exile_core/models/item/kept.json\n'):
                result = resources.compare(f.name, 'fixture')
        self.assertEqual(result['differences']['blockstates']['rows'], [{'id': 'lost', 'category': 'variants'}])
        self.assertEqual(result['differences']['models/item']['rows'], [{'id': 'lost', 'category': 'generated item'}])

    def test_invalid_jar_fails_instead_of_reporting_no_differences(self):
        with tempfile.NamedTemporaryFile() as f:
            with zipfile.ZipFile(f, 'w'):
                pass
            f.flush()
            with self.assertRaises(KeyError):
                resources.compare(f.name, 'fixture')


if __name__ == '__main__':
    unittest.main()
