"""Regression tests for the z-fighting geometry (tools/model-preview/coplanar.py) and the rug stagger."""
import copy
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'tools/model-preview'))
sys.path.insert(0, str(ROOT / 'tools/decor'))
from coplanar import check, separate  # noqa: E402
from stagger_rug import TURNS, stagger  # noqa: E402

FACE = {'texture': '#0', 'uv': [0, 0, 16, 16]}
RUG = {'from': [-8, 0.25, -8], 'to': [24, 0.25, 24], 'faces': {'up': dict(FACE), 'down': dict(FACE)}}


def box(lo, hi, texture='#a', **faces):
    return {'from': lo, 'to': hi, 'faces': faces or {d: {'texture': texture, 'uv': [0, 0, 1, 1]}
                                                     for d in ('north', 'south', 'east', 'west', 'up', 'down')}}


class Coplanar(unittest.TestCase):
    def test_wide_rug_spills_onto_its_neighbour(self):
        self.assertTrue(any(h.startswith('spill') for h in check([copy.deepcopy(RUG)], True)))

    def test_staggered_rug_is_clean_in_every_facing(self):
        for turn in TURNS.values():
            self.assertEqual(check(stagger(copy.deepcopy(RUG), turn), True), [])

    def test_plane_on_the_floor_is_a_boundary_hit_and_separates_upward(self):
        els = [{'from': [0, 0, 0], 'to': [16, 0, 16], 'faces': {'up': {'texture': '#a'}}}]
        self.assertTrue(check(els, True)[0].startswith('boundary'))
        separate(els)
        self.assertEqual(els[0]['from'][1], 0.05)  # lifted into its own block, not sunk into the floor
        self.assertEqual(check(els, True), [])

    def test_detail_on_a_face_is_lifted_and_the_base_stays(self):
        base, plate = box([0, 0, 0], [16, 8, 16]), box([4, 2, 0], [12, 6, 1], texture='#b')
        els = [base, plate]
        self.assertTrue(any(h.startswith('coplanar') for h in check(els, True)))
        separate(els)
        self.assertEqual(els[0]['from'], [0, 0, 0])
        self.assertEqual(els[1]['from'][2], -0.05)
        self.assertEqual([h for h in check(els, True) if h.startswith('coplanar')], [])

    def test_same_texture_projected_overlap_is_invisible(self):
        els = [box([0, 0, 0], [16, 1, 16]), box([4, 0, 4], [12, 1, 12])]
        for el in els:
            for f in el['faces'].values():
                f.pop('uv')
        self.assertEqual([h for h in check(els, False) if h.startswith('coplanar')], [])

    def test_flat_plane_with_both_faces_moves_once(self):
        els = [{'from': [3, 0.25, 3], 'to': [13, 0.25, 4], 'faces': {'up': {'texture': '#t'}, 'down': {'texture': '#t'}}},
               {'from': [3, 0.25, 3], 'to': [4, 0.25, 13], 'faces': {'up': {'texture': '#t', 'rotation': 90},
                                                                     'down': {'texture': '#t', 'rotation': 90}}}]
        separate(els)
        self.assertEqual(check(els, True), [])

    def test_separate_is_idempotent(self):
        els = [box([0, 0, 0], [16, 8, 16]), box([4, 2, 0], [12, 6, 1], texture='#b')]
        separate(els)
        once = copy.deepcopy(els)
        self.assertEqual(separate(els), [])
        self.assertEqual(els, once)


if __name__ == '__main__':
    unittest.main()
