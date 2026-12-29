"""Canopy and terrain contracts. Run through texture unittest discovery."""
import json
import unittest
from pathlib import Path

import numpy as np

import canopy
import terrain


class TerrainTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.outputs = [*canopy.sprites(), *terrain.sprites()]
        cls.art = {p: np.asarray(image) for p, image in cls.outputs}

    def test_slots(self):
        self.assertEqual(len(self.outputs), len(self.art))
        for p, a in self.art.items():
            with self.subTest(name=p.stem):
                self.assertEqual(a.shape, (16, 16, 4))
                cutout = p.stem.endswith("_leaves") or p.stem.startswith("pebbles_")
                self.assertEqual(set(a[:, :, 3].flat), {0, 255} if cutout else {255})

    def test_scion_models(self):
        assets = canopy.WILD.parents[1]
        table = json.loads(Path(__file__).with_name("block_drafts").joinpath("faces.json").read_text())
        fitted = {name for sheet in table.values() for cell in sheet["cells"] for name in cell}
        for stem in canopy.ORCHARD:
            key = f"{stem}_leaves"
            texture = f"exile_wilderness:block/{key}"
            self.assertNotIn(texture, fitted)
            state = json.loads((assets / "blockstates" / f"{key}.json").read_text())
            self.assertEqual(state["variants"][""]["model"], texture)
            model = json.loads((assets / "models/block" / f"{key}.json").read_text())
            self.assertEqual(model["textures"]["all"], texture)
            self.assertEqual(model["render_type"], "minecraft:cutout_mipped")

    def test_canopy_density(self):
        shapes = set()
        for p, a in self.art.items():
            if not p.stem.endswith("_leaves"):
                continue
            mask = a[:, :, 3] > 0
            self.assertTrue(145 <= mask.sum() <= 200, p.stem)
            if p.parent == canopy.WILD:
                shapes.add(mask.tobytes())
        self.assertEqual(len(shapes), len(canopy.ORCHARD))
        fir = self.art[canopy.BLOOM / "fir_leaves.png"]
        snowy = self.art[canopy.BLOOM / "snowy_fir_leaves.png"]
        self.assertTrue(np.array_equal(fir[:, :, 3], snowy[:, :, 3]))
        self.assertFalse(np.array_equal(fir, snowy))

    def test_ore_hosts_and_contrast(self):
        # A coarse visibility guard at native scale. Count distinct value
        # changes even where the stone and mineral have similar hues.
        weights = np.array([0.299, 0.587, 0.114])
        for name, rock in terrain.ROCKS.items():
            base = self.art[rock.folder / f"{name}.png"]
            for ore in rock.ores.split():
                with self.subTest(host=name, ore=ore):
                    painted = self.art[rock.folder / (terrain.ore_name(name, ore) + ".png")]
                    mask = terrain.mineral(ore).alpha > 0
                    self.assertTrue(np.array_equal(base[~mask], painted[~mask]))
                    self.assertTrue(30 <= mask.sum() <= 100)
                    diff = np.abs((painted[:, :, :3] @ weights) - (base[:, :, :3] @ weights))
                    self.assertGreaterEqual(np.count_nonzero(diff > 45), 12)

    def test_terrain_transitions(self):
        for rock in terrain.WEATHERED:
            base = self.art[canopy.BLOOM / f"{rock}.png"]
            weathered = self.art[canopy.BLOOM / f"mossy_{rock}.png"]
            self.assertTrue(50 <= np.any(base != weathered, axis=2).sum() <= 100)
        for prefix in ("", "coarse_"):
            self.assertIn(canopy.UNDER / (prefix + "deepsoil.png"), self.art)
        stone = self.art[canopy.DEEP / "sculk_stone.png"]
        bank = self.art[canopy.DEEP / "blooming_sculk_stone.png"]
        self.assertTrue(np.array_equal(stone[9:], bank[9:]))
