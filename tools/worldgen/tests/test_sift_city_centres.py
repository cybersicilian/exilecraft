import os
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import sift_city_centres as scc
from sift_city_centres import COMPOUND, INT, LIST, STRING


def state(name, **props):
    out = {"Name": (STRING, name)}
    if props:
        out["Properties"] = (COMPOUND, {k: (STRING, v) for k, v in props.items()})
    return out


def template(size, cells, extra=None):
    """A structure template from {(x, y, z): state}; every other cell is left out, as structure voids are."""
    palette, blocks = [], []
    for pos, st in cells.items():
        if st not in palette:
            palette.append(st)
        blocks.append({"pos": (LIST, (INT, list(pos))), "state": (INT, palette.index(st))})
    root = {"size": (LIST, (INT, list(size))), "palette": (LIST, (COMPOUND, palette)),
            "blocks": (LIST, (COMPOUND, blocks)), "entities": (LIST, (COMPOUND, [])), "DataVersion": (INT, 3955)}
    root.update(extra or {})
    return root


def frame(low):
    """A small upright ring of reinforced deepslate, 5 wide and 4 tall, its low corner at `low`."""
    x0, y0, z0 = low
    return {(x0 + dx, y0 + dy, z0): state(scc.FRAME) for dx in range(5) for dy in range(4)
            if dx in (0, 4) or dy in (0, 3)}


def sift_centre(low=(2, 1, 3), consoles=8, seats=False):
    cells = frame(low)
    for i in range(consoles):   # a row of consoles on the floor in front of the frame
        cells[(low[0] - 2 + i, low[1] - 1, low[2] + 2)] = state(scc.CONSOLE, lit="false")
        if seats:
            cells[(low[0] - 2 + i, low[1] - 2, low[2] + 2)] = state("minecraft:deepslate_bricks")
    cells[(0, 0, 0)] = state("minecraft:deepslate_tiles")
    return template((12, 8, 8), cells)


def dnt_centre(low=(6, 3, 5)):
    cells = frame(low)
    for x in range(20):
        for z in range(12):
            cells.setdefault((x, low[1] - 1, z), state("minecraft:deepslate_bricks"))
    return template((20, 10, 12), cells)


class NbtTest(unittest.TestCase):
    def test_round_trip_is_exact(self):
        root = dnt_centre()
        root["odd"] = (COMPOUND, {"b": (scc.BYTE, -3), "l": (scc.LONG, 1 << 40), "f": (scc.FLOAT, 0.5),
                                  "d": (scc.DOUBLE, 2.25), "s": (scc.SHORT, 7), "raw": (scc.BYTES, b"\x00\x01"),
                                  "ints": (scc.INTS, [1, -2]), "longs": (scc.LONGS, [3, -4]),
                                  "none": (LIST, (scc.END, []))})
        data = scc.write_nbt("", root)
        name, back = scc.read_nbt(data)
        self.assertEqual(name, "")
        self.assertEqual(back, root)
        self.assertEqual(scc.write_nbt(name, back), data)


class MergeTest(unittest.TestCase):
    def test_consoles_go_where_the_sift_has_them_against_the_frame(self):
        base, sift = dnt_centre(), sift_centre()
        before = len(base["blocks"][1][1])
        placed = scc.merge(base, sift)
        self.assertEqual(len(placed), 8)
        # the Sift's row starts two west of the frame, on the floor under it, two south: the same against the base's
        self.assertEqual(sorted(placed), [(4 + i, 2, 7) for i in range(8)])
        self.assertEqual(scc.problems(base, "merged"), [])
        self.assertEqual(len(base["blocks"][1][1]), before)   # floor cells were replaced, none added
        console = [s for s in base["palette"][1][1] if s["Name"][1] == scc.CONSOLE]
        self.assertEqual(console, [state(scc.CONSOLE, lit="false")])   # the state came over whole

    def test_a_cell_the_base_leaves_out_is_added(self):
        base, sift = dnt_centre(), sift_centre()
        base["blocks"] = (LIST, (COMPOUND, [b for b in base["blocks"][1][1] if tuple(b["pos"][1][1]) != (4, 2, 7)]))
        before = len(base["blocks"][1][1])
        scc.merge(base, sift)
        self.assertEqual(len(base["blocks"][1][1]), before + 1)
        self.assertEqual(scc.problems(base, "merged"), [])

    def test_a_merged_centre_merges_to_itself(self):
        base, sift = dnt_centre(), sift_centre()
        scc.merge(base, sift)
        once = scc.write_nbt("", base)
        scc.merge(base, sift)
        self.assertEqual(scc.write_nbt("", base), once)

    def test_a_console_on_a_candle_or_in_the_air_is_seated(self):
        base, sift = dnt_centre(), sift_centre(seats=True)
        cells = {(4, 1, 7): state("minecraft:candle", lit="false"), (5, 1, 7): state("minecraft:deepslate_tile_stairs"),
                 (6, 1, 7): state("minecraft:deepslate_tiles")}   # (7..11, 1, 7) are left out: open
        palette = base["palette"][1][1]
        for pos, st in cells.items():
            palette.append(st)
            base["blocks"][1][1].append({"pos": (LIST, (INT, list(pos))), "state": (INT, len(palette) - 1)})
        scc.merge(base, sift)
        under = {tuple(b["pos"][1][1]): palette[b["state"][1]]["Name"][1] for b in base["blocks"][1][1]
                 if b["pos"][1][1][1] == 1 and b["pos"][1][1][2] == 7}
        self.assertEqual(under.pop((6, 1, 7)), "minecraft:deepslate_tiles")   # a whole block stays the overhaul's
        self.assertEqual(sorted(under), [(x, 1, 7) for x in range(4, 12) if x != 6])
        self.assertEqual(set(under.values()), {"minecraft:deepslate_bricks"})
        self.assertEqual(scc.problems(base, "merged"), [])

    def test_every_palette_learns_the_console(self):
        base, sift = dnt_centre(), sift_centre()
        one = base.pop("palette")[1][1]
        base["palettes"] = (LIST, (LIST, [(COMPOUND, list(one)), (COMPOUND, list(one))]))
        scc.merge(base, sift)
        for palette in base["palettes"][1][1]:
            self.assertEqual(palette[1][-1]["Name"][1], scc.CONSOLE)

    def test_refusals(self):
        with self.assertRaisesRegex(scc.Refused, "differ in shape"):
            wide = dnt_centre()
            wide["blocks"][1][1].append({"pos": (LIST, (INT, [19, 9, 11])), "state": (INT, 0)})
            scc.merge(wide, sift_centre())
        with self.assertRaisesRegex(scc.Refused, "9 consoles"):
            scc.merge(dnt_centre(), sift_centre(consoles=9))
        with self.assertRaisesRegex(scc.Refused, "outside the centre"):
            scc.merge(dnt_centre(low=(1, 3, 5)), sift_centre())
        with self.assertRaisesRegex(scc.Refused, "no minecraft:reinforced_deepslate frame"):
            scc.merge(template((4, 4, 4), {(0, 0, 0): state("minecraft:stone")}), sift_centre())


class JarTest(unittest.TestCase):
    def test_writes_and_checks_three_centres(self):
        with tempfile.TemporaryDirectory() as tmp:
            sift, dnt, out = (os.path.join(tmp, n) for n in ("sift.jar", "dnt.jar", "out"))
            for jar, make in ((sift, sift_centre), (dnt, dnt_centre)):
                with zipfile.ZipFile(jar, "w") as z:
                    for name in scc.CENTRES:
                        z.writestr(scc.INNER.format(name), scc.write_nbt("", make()))
            args = ["--sift", sift, "--dnt", dnt, "--out", out]
            self.assertEqual(scc.main(args + ["--check"]), 1)   # nothing shipped yet
            self.assertEqual(scc.main(args), 0)
            self.assertEqual(sorted(os.listdir(out)), [n + ".nbt" for n in scc.CENTRES])
            self.assertEqual(scc.main(args + ["--check"]), 0)
            with open(os.path.join(out, "city_center_2.nbt"), "wb") as f:   # the overhaul's own, unmerged
                f.write(scc.write_nbt("", dnt_centre()))
            self.assertEqual(scc.main(args + ["--check"]), 1)


if __name__ == "__main__":
    unittest.main()
