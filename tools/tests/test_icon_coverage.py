"""Check the resources used by creation, the HUD and tooltips, without starting Minecraft.

Run with EXILE_ICON_DIST=1 to read the assembled dist JARs instead of the resource trees.
"""
import json
import os
import struct
import unittest
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]


class IconCoverage(unittest.TestCase):
    def assets(self, module):
        folder = ROOT / 'mods' / module.replace('_', '-')
        if os.environ.get('EXILE_ICON_DIST') == '1':
            return self.enterContext(ZipFile(folder / 'dist' / f'{module}.jar')).read
        return lambda path: (folder / 'src/main/resources' / path).read_bytes()

    def sprite(self, read, path, size=(16, 16)):
        raw = read(path)
        self.assertTrue(raw.startswith(b'\x89PNG\r\n\x1a\n'), path)
        self.assertEqual(size, struct.unpack('>II', raw[16:24]), path)
        return raw

    def test_all_species_slots_and_body_figures(self):
        read = self.assets('exile_core')
        roster = json.loads(read('data/exile_core/exile/characters/species.json'))['species']
        plates = json.loads(read('assets/exile_core/body_plates.json'))
        figures = json.loads(read('assets/exile_core/hud_figures.json'))
        for entry in roster:
            name = entry['id']
            with self.subTest(species=name):
                for side in ('verb', 'price'):
                    if entry.get(side):
                        self.sprite(read, f'assets/exile_core/textures/gui/sprites/species/{name}/{side}.png')
                self.sprite(read, f'assets/exile_core/textures/ledger/body/{name}.png', (784, 192))
                self.assertEqual(6, len(plates[name]))
                self.assertEqual(27, len(figures[name]))
                self.assertTrue(all(len(row) == 16 for row in figures[name]))

    def test_named_modifiers_have_distinct_sprites(self):
        read = self.assets('exile_tinkers')
        lang = json.loads(read('assets/exile_tinkers/lang/en_us.json'))
        table = json.loads(read('assets/exile_tinkers/tinkering/modifier_icons.json'))
        named = {k.split('.')[2] for k in lang if k.startswith('modifier.exile_tinkers.')}
        self.assertTrue(named)
        seen = {}
        for name in sorted(named):
            with self.subTest(modifier=name):
                ref = table[f'exile_tinkers:{name}']
                ns, path = ref.split(':')
                pixels = self.sprite(read, f'assets/{ns}/textures/{path}.png')
                self.assertEqual(name, seen.setdefault(pixels, name))


if __name__ == '__main__':
    unittest.main()
