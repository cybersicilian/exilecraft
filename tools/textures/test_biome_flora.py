"""Offline art invariants for the two-plane flora. Run with the other texture checks."""
from __future__ import annotations

import unittest
from itertools import product

from PIL import Image

import biome_flora
import gardens
import mushroom_fit


def mask(image: Image.Image) -> set[tuple[int, int]]:
    return {(x, y) for y in range(16) for x in range(16) if image.getpixel((x, y))[3]}


def tall_pairs():
    # Upper and lower choices are independent, including waterlogging.
    for plant in ("reed", "cattail"):
        for top, base in product(("", "_waterlogged"), repeat=2):
            yield plant + "_top" + top, plant + "_bottom" + base
    for i in (1, 2):
        yield "pampas_grass_top", f"pampas_grass_{i}_bottom"
        for j in (1, 2):
            yield f"tall_red_oat_grass_{i}_top", f"tall_red_oat_grass_{j}_bottom"
    for plant in ("tall_lupine_blue", "tall_lupine_purple", "tall_mountain_laurel",
                  "wild_sunflower", "wild_corn", "tall_eriophorum"):
        yield plant + "_top", plant + "_bottom"


class FloraTest(unittest.TestCase):
    def test_tall_stems(self):
        plants = {name: mask(image) for _, name, image in biome_flora.sprites()}
        for top, base in tall_pairs():
            with self.subTest(top=top, base=base):
                stalks = {x for x, y in plants[top] if y == 15}
                self.assertTrue(stalks)
                self.assertEqual(stalks, {x for x, y in plants[base] if y == 0})

    def test_garden_harvest_changes_shape(self):
        for kind in gardens.GARDENS:
            with self.subTest(kind=kind):
                leaves = mask(gardens.garden(kind, False))
                ripe = mask(gardens.garden(kind, True))
                self.assertLess(leaves, ripe)
                self.assertGreaterEqual(len(ripe - leaves), 3)
                self.assertGreaterEqual(min(y for x, y in ripe), 4)  # 12px garden

    def test_white_button_lookalikes(self):
        caps = mushroom_fit.sprites()
        self.assertEqual(mask(caps["block/mushroom/puffball"]), mask(caps["block/mushroom/death_cap"]))

    def test_no_floating_pixels(self):
        plants = [(name, image) for _, name, image in biome_flora.sprites()]
        plants.extend((kind, gardens.garden(kind, ready)) for kind in gardens.GARDENS for ready in (False, True))
        plants.extend((name, im) for name, im in mushroom_fit.sprites().items() if name.startswith("block/"))
        for name, image in plants:
            with self.subTest(name=name):
                self.assertEqual(image.size, (16, 16))
                self.assertEqual({v for _, v in image.getchannel("A").getcolors()}, {0, 255})
                pixels = mask(image)
                stack = [(x, y) for x, y in pixels if y == 15]
                while stack:
                    x, y = stack.pop()
                    if (x, y) in pixels:
                        pixels.remove((x, y))
                        stack.extend((x + i, y + j) for i, j in product((-1, 0, 1), repeat=2))
                self.assertFalse(pixels, pixels)


if __name__ == "__main__":
    unittest.main()
