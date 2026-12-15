"""The authoring half of sculpt.py, without Blender:  python3 tools/blender/test_sculpt.py"""
from __future__ import annotations

import math
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sculpt  # noqa: E402

T = "ns:tile"


class SculptTest(unittest.TestCase):
    def test_straight_box_cut_at_block_grid_with_grid_uvs(self):
        els = sculpt.Part("p").box((0.5, 0, 0), (2.25, 1, 1), T).elements()
        self.assertEqual([(e["from"][0], e["to"][0]) for e in els], [(8, 16), (16, 32), (32, 36)])
        self.assertEqual(els[0]["faces"]["south"]["uv"], [8, 0, 16, 16])   # from the block grid, not the box
        self.assertNotIn("east", els[0]["faces"])                         # inner cut faces are left out
        self.assertIn("east", els[2]["faces"])

    def test_turned_box_in_equal_pieces_each_within_a_tile(self):
        els = sculpt.Part("p").box((0, 0, 0), (2.5, 0.25, 0.5), T, turn=("z", 22.5, (0, 0, 0))).elements()
        self.assertEqual(len(els), 3)
        for e in els:
            self.assertEqual(e["rotation"], {"axis": "z", "angle": 22.5, "origin": [0, 0, 0]})
            for f in e["faces"].values():
                self.assertTrue(all(0 <= v <= 16 for v in f["uv"]))

    def test_bad_turn_and_empty_box_refused(self):
        with self.assertRaises(ValueError):
            sculpt.Part("p").box((0, 0, 0), (1, 1, 1), T, turn=("y", 30, (0, 0, 0)))
        with self.assertRaises(ValueError):
            sculpt.Part("p").box((0, 0, 0), (1, 0, 1), T)

    def test_face_textures_and_left_out_faces(self):
        el = sculpt.Part("p").box((0, 0, 0), (1, 1, 1), {"side": T, "up": "ns:top", "down": None}).elements()[0]
        self.assertEqual(el["faces"]["up"]["texture"], "ns:top")
        self.assertNotIn("down", el["faces"])
        self.assertEqual(el["faces"]["north"]["texture"], T)

    def test_octagon_ring_closes_its_corners(self):
        part = sculpt.octagon(sculpt.Part("p"), 1.5, 1.5, 1.5, 1.5, 1.0, 0, 1, T, hole=(0.5, 0.5))
        turned = [b for b in part.boxes if b.turn]
        self.assertEqual(len(turned), 4)
        for b in turned:                                     # each cut is the diagonal of its corner cell
            self.assertAlmostEqual(b.hi[0] - b.lo[0], math.sqrt(2))
            self.assertIn(b.turn[1], (45.0, -45.0))
        xs = [p[0] for p in part.corners()]
        self.assertAlmostEqual(min(xs), 0.0)
        self.assertAlmostEqual(max(xs), 3.0)

    def test_frame_holds_the_part_within_model_bounds(self):
        part = sculpt.Part("p").box((0, 0, 0), (7, 9, 7), T)
        frame = sculpt.Frame.fit([part])
        for p in part.corners():
            for c in frame.texel(tuple(v * 16 for v in p)):
                self.assertTrue(-16 - 1e-6 <= c <= 32 + 1e-6)
        self.assertEqual(sculpt.Frame.fit([sculpt.Part("q").box((0, 0, 0), (1, 1, 1), T)]).scale, 1.0)


if __name__ == "__main__":
    unittest.main()
