"""Exercise assembled, shipped NBT including two opposing ends without a middle span."""
import json
import unittest

import bridges as b
from templates import blocks_of, read_nbt


class Crossings(unittest.TestCase):
    def test_crossings(self):
        for style in (*b.PALETTES, *b.WOODS):
            variants = ("base", "base_decayed1", "base_decayed2") if style == "stone" else ("base",)
            for variant in variants:
                middle = b.OUT / style / (variant + ".nbt")
                for spans in (0, 1, 2):
                    for turn in (False, True):
                        with self.subTest(style=style, middle=middle.name, spans=spans, turn=turn):
                            self.check_crossing(style, middle, spans, turn)

    def check_crossing(self, style, middle, spans, turn):
        timber = style in b.WOODS
        width, deck = (7, 2) if timber else (9, 4)
        lanes = range(2, width - 2)
        end = b.OUT / style / "edge.nbt"
        blocks = {}
        length = 16 * (spans + 2)
        for i, path in enumerate([end] + [middle] * spans + [end]):
            root = read_nbt(path.read_bytes())
            self.assertEqual((root["size"][0], root["size"][2]), (16, width))
            for x, y, z, name, props in blocks_of(root):
                # Abridged mirrors along X. Wayworks turns the final piece by 180 degrees.
                if i == spans + 1:
                    x = 15 - x
                    if turn:
                        z = width - 1 - z
                key = 16 * i + x, y, z
                self.assertNotIn(key, blocks)
                blocks[key] = name, props
        for x in range(length):
            d = min(x, length - 1 - x)
            y = min(d, deck) if timber else sum(d >= step for step in (1, 5, 7, 9))
            for z in lanes:
                name, props = blocks[x, y, z]
                self.assertNotIn(name, ("minecraft:air", "minecraft:structure_void", "minecraft:gravel"), (x, y, z))
                if d in ((0, 1, 2) if timber else (0, 1, 5, 7, 9)):
                    self.assertTrue(name.endswith("_stairs"), (x, name))
                    self.assertEqual(props["facing"], "east")  # before the last piece is mirrored
                for dy in (1, 2):
                    self.assertEqual(blocks[x, y + dy, z][0], "minecraft:air", (x, y, z))
            for z in (1, width - 2):
                if d < 2 and not timber:
                    continue
                self.assertNotEqual(blocks[x, y + 1, z][0], "minecraft:air", (x, y, z))

    def test_special_approaches(self):
        for style, (deck, *_) in b.SPECIAL.items():
            root = read_nbt((b.OUT / style / "edge.nbt").read_bytes())
            blocks = {(x, y, z): name for x, y, z, name, _ in blocks_of(root)}
            for x in range(16):
                y = min(x, deck)
                for z in (2, 3, 4):
                    self.assertNotEqual(blocks[x, y, z], "minecraft:air")
                    if x <= deck:
                        self.assertTrue(blocks[x, y, z].endswith("_stairs"))
                    self.assertIn(blocks[x, y + 1, z], ("minecraft:air", "minecraft:rail"))
                    self.assertEqual(blocks[x, y + 2, z], "minecraft:air")
                for z in (1, 5):
                    self.assertNotEqual(blocks[x, y + 1, z], "minecraft:air")

    def test_bank_fit(self):
        configs = list((b.OUT.parent / "abridged/bridge_config").glob("*/*.json"))
        self.assertEqual(len(configs), 13)
        for path in configs:
            config = json.loads(path.read_text())
            self.assertLessEqual(config["max_height_difference"], 1)
            edge = b.OUT / (config["edge_template"].split(":")[1] + ".nbt")
            self.assertEqual(config["width"], read_nbt(edge.read_bytes())["size"][2])

    def test_weathering_preserves_solids(self):
        for kind in ("stone", "tuff"):
            rules = (b.OUT.parent / ("worldgen/processor_list/" + kind + ".json")).read_text()
            for hazard in ("minecraft:air", "minecraft:gravel"):
                self.assertNotIn(hazard, rules)


if __name__ == "__main__":
    unittest.main()
