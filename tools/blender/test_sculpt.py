"""Tests for sculpt.py (no Blender): boxes cut at block edges take their tile one texel a texel, so block_export's
check finds no mixel in anything they make.

    python3 tools/blender/test_sculpt.py
"""
from __future__ import annotations

import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import block_export as be  # noqa: E402
import sculpt as s  # noqa: E402

TILE = "t:block/plate"


def problems(elements) -> list[str]:
    with tempfile.TemporaryDirectory() as d:
        path = Path(d) / "m.json"
        path.write_text(json.dumps(s.model(elements, TILE)))
        return be.check(path, {"t": None, "minecraft": None})


class SculptTest(unittest.TestCase):
    def test_a_long_box_is_cut_at_block_edges_with_no_inner_faces(self):
        els = s.box((-16, 0, 0), (32, 2, 4), TILE)
        self.assertEqual([e["from"][0] for e in els], [-16, 0, 16])
        self.assertNotIn("east", els[0]["faces"])
        self.assertNotIn("west", els[1]["faces"])
        self.assertEqual(problems(els), [])

    def test_grid_uv_follows_the_block(self):
        el = s.box((20, 3, 5), (24, 9, 6), TILE)[0]
        self.assertEqual(el["faces"]["south"]["uv"], [4, 7, 8, 13])

    def test_a_turned_box_keeps_its_turn_in_every_piece(self):
        els = s.box((-15, -15, 6), (-12, 15, 9), TILE, s.Turn("x", -22.5, (-13.5, 0, 8)))
        self.assertEqual(len(els), 2)
        self.assertTrue(all(e["rotation"]["angle"] == -22.5 for e in els))
        self.assertEqual(problems(els), [])

    def test_centred_details_show_the_middle_of_their_tile(self):
        el = s.box((4, 4, 15), (10, 10, 16), {"south": "t:block/dial", "*": TILE}, uv="centre")[0]
        self.assertEqual(el["faces"]["south"]["uv"], [5, 5, 11, 11])
        with self.assertRaises(ValueError):
            s.box((0, 0, 0), (20, 2, 2), TILE, uv="centre")

    def test_mirror_swaps_sides_and_reverses_turns_off_x(self):
        west = s.box((-13.5, 23, 1), (-2.5, 25, 4), {"west": "t:block/a", "*": TILE}, s.Turn("z", 45.0, (-8, 24, 2.5)))
        east = s.mirror_x(west, 8)
        self.assertEqual(east[0]["rotation"]["angle"], -45.0)
        self.assertEqual(east[0]["rotation"]["origin"], [24, 24, 2.5])
        self.assertIn("east", east[-1]["faces"])
        self.assertEqual(problems(west + east), [])

    def test_bad_turns_and_flat_boxes_are_refused(self):
        with self.assertRaises(ValueError):
            s.Turn("x", 30.0, (0, 0, 0))
        with self.assertRaises(ValueError):
            s.box((0, 0, 0), (4, 0, 4), TILE)


class LargeSculptTest(unittest.TestCase):
    """Parts in blocks, octagons and frames (a machine wider than three blocks, drawn at scale)."""

    def test_a_part_is_cut_in_texels_and_skips_faces(self):
        els = s.Part("p").box((0.5, 0, 0), (2.25, 1, 1), TILE, skip=("down",)).elements()
        self.assertEqual([(e["from"][0], e["to"][0]) for e in els], [(8, 16), (16, 32), (32, 36)])
        self.assertTrue(all("down" not in e["faces"] for e in els))
        self.assertEqual(problems(els), [])

    def test_a_part_refuses_a_turn_the_game_cannot_draw(self):
        with self.assertRaises(ValueError):
            s.Part("p").box((0, 0, 0), (1, 1, 1), TILE, turn=("y", 30.0, (0, 0, 0)))

    def test_an_octagon_ring_closes_its_corners_and_can_hide_its_hole(self):
        ring = s.octagon(s.Part("p"), 1.5, 1.5, 1.5, 1.5, 1.0, 0, 1, TILE, hole=(0.5, 0.5), inside=False)
        turned = [b for b in ring.boxes if b.turn]
        self.assertEqual(len(turned), 4)
        for b in turned:                                     # each cut is the diagonal of its corner cell
            self.assertAlmostEqual(b.hi[0] - b.lo[0], 2 ** 0.5)
        xs = [p[0] for p in ring.corners()]
        self.assertAlmostEqual(min(xs), 0.0)
        self.assertAlmostEqual(max(xs), 3.0)
        north = ring.boxes[0].tiles                          # its face into the hole is left out
        self.assertIsNone(north["south"])
        self.assertEqual(problems(ring.elements()), [])

    def test_a_frame_holds_a_large_part_within_the_model_bounds(self):
        part = s.Part("p").box((0, 0, 0), (7, 9, 7), TILE)
        frame = s.Frame.fit([part])
        for p in part.corners():
            for c in frame.texel(tuple(v * 16 for v in p)):
                self.assertTrue(-16 - 1e-6 <= c <= 32 + 1e-6)
        self.assertEqual(s.Frame.fit([s.Part("q").box((0, 0, 0), (1, 1, 1), TILE)]).scale, 1.0)

    def test_a_scaled_model_is_judged_at_its_drawn_size(self):
        els = s.Part("p").box((0, 0, 0), (2, 1, 1), TILE).elements()
        for el in els:                                       # shrunk by 2, as export_scaled does
            el["from"] = [c / 2 for c in el["from"]]
            el["to"] = [c / 2 for c in el["to"]]
        with tempfile.TemporaryDirectory() as d:
            path = Path(d) / "m.json"
            path.write_text(json.dumps(s.model(els, TILE)))
            self.assertNotEqual(be.check(path, {"t": None, "minecraft": None}), [])
            self.assertEqual(be.check(path, {"t": None, "minecraft": None}, scale=2.0), [])


if __name__ == "__main__":
    unittest.main()
