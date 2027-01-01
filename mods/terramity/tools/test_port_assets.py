"""Regression checks for model and texture imports; no upstream archive required."""
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import port_assets


class FakeJar:
    def __init__(self, files):
        self.files = files

    def has(self, name):
        return name in self.files

    def read(self, name):
        return self.files[name]

    def json(self, name):
        return json.loads(self.read(name))


class ModelImportTest(unittest.TestCase):
    def test_same_path_texture_parent_animation_and_owned(self):
        prefix = 'assets/terramity/'
        files = {
            prefix + 'models/block/stone.json': b'{"parent":"terramity:block/base","textures":{"all":"terramity:block/stone","other":"terramity:block/owned"}}',
            prefix + 'models/block/base.json': b'{"parent":"minecraft:block/cube_all"}',
            prefix + 'textures/block/stone.png': b'png',
            prefix + 'textures/block/stone.png.mcmeta': b'animation',
            prefix + 'textures/block/owned.png': b'upstream',
        }
        with tempfile.TemporaryDirectory() as tmp, patch.object(port_assets, 'RES', Path(tmp)):
            owned = prefix + 'textures/block/owned.png'
            target = Path(tmp) / owned
            target.parent.mkdir(parents=True)
            target.write_bytes(b'local')
            writer = port_assets.Writer([owned])
            port_assets.copy_model(FakeJar(files), writer, 'block/stone', set())
            self.assertEqual((Path(tmp) / (prefix + 'textures/block/stone.png')).read_bytes(), b'png')
            self.assertEqual((Path(tmp) / (prefix + 'textures/block/stone.png.mcmeta')).read_bytes(), b'animation')
            self.assertTrue((Path(tmp) / (prefix + 'models/block/base.json')).exists())
            self.assertEqual(target.read_bytes(), b'local')
            self.assertNotIn(owned, writer.written)

    def test_fluid_container_is_converted_without_changing_fluid(self):
        name = 'assets/terramity/models/item/stygian_blood_bucket.json'
        jar = FakeJar({name: b'{"parent":"forge:item/bucket_drip","loader":"forge:fluid_container","fluid":"terramity:stygian_blood"}'})
        with tempfile.TemporaryDirectory() as tmp, patch.object(port_assets, 'RES', Path(tmp)):
            port_assets.copy_model(jar, port_assets.Writer(), 'item/stygian_blood_bucket', set())
            model = json.loads((Path(tmp) / name).read_text())
            self.assertEqual(model, {'parent': 'neoforge:item/bucket_drip', 'loader': 'neoforge:fluid_container', 'fluid': 'terramity:stygian_blood'})


if __name__ == '__main__':
    unittest.main()
