"""Unit tests for wall_lanterns.py. Run: python3 -I tools/perf/test_wall_lanterns.py"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import wall_lanterns as w  # noqa: E402


def pack(indices, bits):
    """Indices packed the way 1.16+ chunk sections pack them: no entry spans two longs, as signed longs."""
    per = 64 // bits
    out = []
    for start in range(0, len(indices), per):
        word = 0
        for k, i in enumerate(indices[start:start + per]):
            word |= i << (k * bits)
        out.append(word - (1 << 64) if word >= 1 << 63 else word)
    return out


class PaletteTests(unittest.TestCase):
    def test_single_entry_fills_section(self):
        _, counts = w.palette_counts({'block_states': {'palette': [{'Name': 'minecraft:air'}]}})
        self.assertEqual(counts, [4096])

    def test_unpacks_four_bit_indices(self):
        indices = [0] * 4000 + [1] * 90 + [2] * 6
        section = {'block_states': {'palette': [{}, {}, {}], 'data': pack(indices, 4)}}
        self.assertEqual(w.palette_counts(section)[1], [4000, 90, 6])

    def test_unpacks_wide_indices_with_sign_bit(self):
        palette = [{} for _ in range(40)]  # 6 bits: 10 per long, top bits unused
        indices = [(i * 7) % 40 for i in range(4096)]
        section = {'block_states': {'palette': palette, 'data': pack(indices, 6)}}
        counts = w.palette_counts(section)[1]
        self.assertEqual(sum(counts), 4096)
        self.assertEqual(counts[39], indices.count(39))

    def test_wall_lantern_names(self):
        for name in ('amendments:wall_lantern', 'amendments:wall_soul_lantern', 'amendments:chipped/wall_ender_lantern'):
            self.assertTrue(w.WALL_LANTERN.match(name), name)
        for name in ('minecraft:lantern', 'mcwlights:chain_wall_lantern', 'amendments:hanging_flower_pot'):
            self.assertFalse(w.WALL_LANTERN.match(name), name)


if __name__ == '__main__':
    unittest.main()
