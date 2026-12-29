"""Offline contract checks for structure texture slots and model routing."""
import json
import unittest
from pathlib import Path

import numpy as np

import structure_faces as art


class StructureFacesTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.outputs = list(art.sprites())
        cls.faces = dict(cls.outputs)
        cls.images = {p.stem: np.asarray(im) for p, im in cls.faces.items()}

    def test_grid_and_ownership(self):
        self.assertEqual(len(self.outputs), len(self.faces))
        self.assertEqual(len(self.images), len(self.faces))
        table = Path(__file__).parent / "block_drafts/faces.json"
        fitted = {k for group in json.loads(table.read_text()).values()
                  for cell in group["cells"] for k in cell}
        for path, im in self.faces.items():
            with self.subTest(name=path.stem):
                self.assertEqual(im.size, (16, 16))
                self.assertEqual(im.mode, "RGBA")
                self.assertIsNotNone(im.getcolors(16))
                alpha = set(self.images[path.stem][:, :, 3].flat)
                self.assertEqual(alpha, {0, 255} if path.stem in art.WEBS else {255})
                ns = path.parts[path.parts.index("assets") + 1]
                texture = "/".join(path.with_suffix("").parts[path.parts.index("textures") + 1:])
                self.assertNotIn(f"{ns}:{texture}", fitted)

    def test_trap_variants(self):
        root = art.WILD.parents[1]
        for trap, slot in [("warding_eye", "north"), ("dart_trap", "front")]:
            states = json.loads((root / "blockstates" / f"{trap}.json").read_text())["variants"]
            self.assertEqual(len(states), 24 if trap == "warding_eye" else 12)
            for key, variant in states.items():
                props = dict(field.split("=") for field in key.split(","))
                model = variant["model"].split(":")[1]
                textures = json.loads((root / "models" / f"{model}.json").read_text())["textures"]
                expected = trap + "_front"
                if props["disarmed"] == "true":
                    expected += "_shut" if trap == "warding_eye" else "_disarmed"
                elif props.get("powered") == "true":
                    expected += "_lit"
                self.assertEqual(textures[slot], "exile_wilderness:block/trap/" + expected, key)
                for texture in textures.values():
                    self.assertIn(texture.split("/")[-1], self.images)

    def test_indicators(self):
        for name, states in [("dart_trap_front", ["", "_disarmed"]),
                             ("warding_eye_front", ["", "_lit", "_shut"])]:
            reference = self.images[name]
            for state in states[1:]:
                diff = np.any(self.images[name+state] != reference, axis=2)
                self.assertGreaterEqual(diff.sum(), 24)
                self.assertFalse(diff[:4].any() or diff[12:].any())
        armed, safe = (self.images["dart_trap_front" + k] for k in ("", "_disarmed"))
        self.assertLess(armed[6:10, 6:10, :3].mean(), safe[6:10, 6:10, :3].mean() - 45)

    def test_finds_and_doors(self):
        root = art.CORE.parents[1] / "models/block"
        for part in ("urn", "sack", "crate", "coffer"):
            textures = json.loads((root / f"find_{part}.json").read_text())["textures"]
            for key, value in textures.items():
                if value.startswith("exile_core:block/find_"):
                    self.assertIn(value.split("/")[-1], self.images)
            if part == "urn":
                self.assertEqual(textures["rim"], "exile_core:block/find_urn_rim")
        for x in (0, 1, 14, 15):
            self.assertTrue(np.array_equal(self.images["wattle_door_top"][-1, x],
                                           self.images["wattle_door_bottom"][0, x]))

    def test_architectural_variants(self):
        for color in art.CLAYS:
            panels = [self.images[f"{p}_{color}_terracotta"] for p in [*art.PUNCHES, "cut"]]
            self.assertEqual(len({panel.tobytes() for panel in panels}), 5)
        bricks = self.images["dark_stone_bricks"]
        for prefix in ("cracked", "bloody"):
            variant = self.images[prefix + "_dark_stone_bricks"]
            changed = int(np.any(bricks != variant, axis=2).sum())
            self.assertTrue(10 <= changed <= 60, changed)
