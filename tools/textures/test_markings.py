"""Offline contracts for mob markings and the WildBirdModel box layout."""
import json
import unittest
from pathlib import Path
from unittest.mock import patch

import numpy as np
from PIL import Image

import markings
import wild_creatures
from entity_sheet import regions


class MarkingTests(unittest.TestCase):
    def test_rig_coverage(self):
        root = Path(__file__).resolve().parents[2] / "mods/exile-frontier/src/main/resources/assets/exile_frontier"
        for name in {**markings.SKINKS, **markings.TOADS, **markings.COATS, **markings.BOSSES}:
            with self.subTest(name=name):
                geo = json.loads((root / f"geo/entity/{name}.geo.json").read_text())["minecraft:geometry"][0]
                k = 2 if name in markings.BOSSES else 1
                d = geo["description"]
                body = np.full((d["texture_height"] * k, d["texture_width"] * k, 4), 255, dtype=np.uint8)
                markings.paint_marks(name, geo, body, np.zeros_like(body))
                self.assertTrue((body[..., 0] < 255).any())
                self.assertTrue((body[..., 3] == 255).all())

    def test_mirrored_sides_skip_glow_and_empty_pixels(self):
        geo = {"description": {"texture_width": 8}, "bones": [
            {"name": "tail", "cubes": [{"size": [1, 2, 3], "uv": [0, 0]}]}]}
        sheet = np.full((5, 8, 4), 255, dtype=np.uint8)
        glow = np.zeros_like(sheet)
        glow[4, 2, 3] = 255
        sheet[4, 4] = 0
        coat = markings.Coat(geo, sheet, glow, "000000")
        coat.mark("tail", "flanks", "0.. 0..")
        self.assertEqual(np.where(sheet[3, :, 0] < 255)[0].tolist(), [2, 4])
        self.assertEqual(sheet[4, 2].tolist(), [255] * 4)
        self.assertEqual(sheet[4, 4].tolist(), [0] * 4)
        with self.assertRaises(ValueError):
            coat.mark("tail", "flanks", "0000")

    def test_bird_sheets(self):
        seen = set()

        def verify(sheet):
            name = sheet.name.split("/")[1]
            seen.add(name)
            with self.subTest(name=name):
                with Image.open(wild_creatures.OUT / (sheet.name + ".png")) as saved:
                    np.testing.assert_array_equal(sheet.im, saved.convert("RGBA"))
                wader = name in ("crane", "heron")
                wing = (0, 13, 1, 4, 8) if wader else (0, 13, 1, 3, 4)
                pixels = np.asarray(sheet.im)

                def face(rect):
                    x, y, w, h = rect
                    return pixels[y:y+h, x:x+w]

                sides = regions(wing)
                # Only the bars mirror. The flecks in the intervening feathers are independent.
                *inks, bars = wild_creatures.WINGS[name]
                left, right = face(sides["west"]), face(sides["east"])[:, ::-1]
                for y, row in enumerate(bars.split()):
                    for x, p in enumerate(row):
                        if p != ".":
                            expected = wild_creatures.rgb(inks[int(p)])
                            self.assertEqual(tuple(left[y, x]), expected)
                            self.assertEqual(tuple(right[y, x]), expected)
                if not wader:
                    tail = regions((8, 8, 2, 1, 1 if name == "quail" else 4))
                    for rect in tail.values():
                        self.assertTrue((face(rect)[..., 3] == 255).all())

        with patch.object(wild_creatures.Sheet, "save", verify):
            wild_creatures.birds()
        self.assertEqual(seen, set(wild_creatures.WINGS))
