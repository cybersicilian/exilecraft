"""Offline coverage of sprite seams, growth, light masks and all six bud frames."""
import unittest

import depths
import dimension_flora as flora
import sky_crops


def mask(image):
    return {(x, y) for y in range(image.height) for x in range(16) if image.getpixel((x, y))[3]}


class TestDepths(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.art = {p.stem: im for p, im in [*depths.sprites(), *flora.sprites()]}
        for key, im in sky_crops.textures().items():
            name = key.split("/")[-1]
            if name.startswith(("starheath", "starmoss", "mistreed")):
                cls.art[name] = im

    def test_native_grid(self):
        for name, im in self.art.items():
            with self.subTest(name=name):
                frames = 7 if name.startswith("glitterkelp") else 6 if name.startswith("oxyhelium_bud") else 1
                self.assertEqual(im.size, (16, 16 * frames))
                self.assertLessEqual({a for _, (_, _, _, a) in im.getcolors()}, {0, 255})
                self.assertTrue(mask(im))
                if name.startswith("selenite_crystal"):
                    self.assertEqual(len(mask(im)), 256)
        self.assertEqual(self.art["urchin"].getbbox()[1], 7)

    def test_roots(self):
        ceiling = {"starmoss", "droopvine", "droopvine_plant", "glowing_vines",
                   "glowing_vines_plant", "glowing_vines_plant_berries", *flora.TRAILS}
        overlays = {value[0] for value in flora.GLOW.values()} | {"trollber_glow"}
        for name, im in self.art.items():
            if name in overlays or name == "sargassum":
                continue
            for top in range(0, im.height, 16):
                with self.subTest(name=name, frame=top // 16):
                    pixels = mask(im.crop((0, top, 16, top + 16)))
                    anchor = 0 if name in ceiling or name.startswith("oxyhelium_bud") else 15
                    todo = [p for p in pixels if p[1] == anchor]
                    while todo:
                        x, y = todo.pop()
                        if (x, y) in pixels:
                            pixels.remove((x, y))
                            todo.extend((i, j) for i in range(x-1, x+2) for j in range(y-1, y+2))
                    self.assertFalse(pixels, sorted(pixels))

    def test_joins(self):
        def edge(name, y):
            return {x for x, row in mask(self.art[name]) if row == y}

        for stem, tip in [("giant_kelp", None), ("ping_pong_sponge", "ping_pong_sponge_top"),
                          ("glitterkelp_plant", "glitterkelp")]:
            self.assertTrue(edge(stem, 0))
            for top in range(0, self.art[stem].height, 16):
                self.assertEqual(edge(stem, 0), edge(stem, top))
                self.assertEqual(edge(stem, 0), edge(stem, top + 15))
            if tip:
                for y in range(15, self.art[tip].height, 16):
                    self.assertEqual(edge(stem, 0), edge(tip, y))
        self.assertEqual(edge("tall_shimmerweed_bottom", 0), edge("tall_shimmerweed_top", 15))
        for stem, ends in [("archaic_vine_plant", ["archaic_vine"]),
                           ("droopvine_plant", ["droopvine"]),
                           ("glowing_vines_plant", ["glowing_vines_plant_berries", "glowing_vines"]),
                           ("oxyhelium_stem", list(flora.BLADDERS)),
                           ("trollvidr", ["unripe_trollber", "trollber"])]:
            foot = edge(stem, 15)
            self.assertTrue(foot)
            for end in [stem, *ends]:
                for y in range(0, self.art[end].height, 16):
                    self.assertEqual(foot, edge(end, y), end)

    def test_harvest_and_glow(self):
        overlays = {name: spec[0] for name, spec in flora.GLOW.items()}
        overlays["trollber"] = "trollber_glow"
        for base, glow in overlays.items():
            self.assertLess(mask(self.art[glow]), mask(self.art[base]))
        for a, b in [("starheath", "starheath_open"), ("mistreed", "mistreed_beaded"),
                     ("unripe_trollber", "trollber"), ("glowing_vines_plant", "glowing_vines_plant_berries")]:
            self.assertGreater(len(mask(self.art[b])), len(mask(self.art[a])), a)
        names = ["sulfur_bud_small", "sulfur_bud_medium", "sulfur_bud_large", "sulfur_cluster"]
        heights = [16 - self.art[name].getbbox()[1] for name in names]
        self.assertEqual(heights, sorted(set(heights)))
        berries = [self.art[f"blisterberry_bush_{i}"].tobytes() for i in range(4)]
        self.assertEqual(len(set(berries)), 4)
