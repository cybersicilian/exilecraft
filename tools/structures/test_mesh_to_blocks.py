"""Checks for the mesh-to-blocks converter: a tower with a pyramid roof written as OBJ, converted, read back.

    python3 -I tools/structures/test_mesh_to_blocks.py
"""
from __future__ import annotations

import subprocess
import sys
import tempfile
import unittest
from collections import Counter
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import templates  # noqa: E402
from voxel import SHAPES  # noqa: E402

TOWER = """mtllib tower.mtl
v 0 0 0
v 8 0 0
v 8 0 8
v 0 0 8
v 0 10 0
v 8 10 0
v 8 10 8
v 0 10 8
v 4 14 4
usemtl wall
f 1 2 6 5
f 2 3 7 6
f 3 4 8 7
f 4 1 5 8
f 1 4 3 2
usemtl roof
f 5 6 9
f 6 7 9
f 7 8 9
f 8 5 9
"""
MTL = """newmtl wall
Kd 0.55 0.55 0.56
newmtl roof
Kd 0.08 0.35 0.25
"""
PALETTE = """{"core": "minecraft:stone", "families": [
 {"id": "wall", "color": "#c1c1c3", "full": "minecraft:polished_diorite", "slab": "minecraft:polished_diorite_slab",
  "stairs": "minecraft:polished_diorite_stairs"},
 {"id": "roof", "color": "#4fab90", "full": "minecraft:waxed_oxidized_cut_copper",
  "slab": "minecraft:waxed_oxidized_cut_copper_slab", "stairs": "minecraft:waxed_oxidized_cut_copper_stairs"}]}"""


class ShapeTable(unittest.TestCase):
    def test_codes(self) -> None:
        self.assertEqual(SHAPES[0].kind, "air")
        self.assertEqual(SHAPES[255].kind, "full")
        bottom = sum(1 << (dx | 0 << 1 | dz << 2) for dx in (0, 1) for dz in (0, 1))
        self.assertEqual((SHAPES[bottom].kind, SHAPES[bottom].half), ("slab", "bottom"))
        north_step = bottom | (1 << (0 | 1 << 1 | 0 << 2)) | (1 << (1 | 1 << 1 | 0 << 2))
        self.assertEqual((SHAPES[north_step].kind, SHAPES[north_step].facing), ("stairs", "north"))
        post = (1 << 0) | (1 << 2)  # one cell column, both layers
        self.assertEqual(SHAPES[post].kind, "post")


class Tower(unittest.TestCase):
    def test_tower(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            d = Path(tmp)
            (d / "tower.obj").write_text(TOWER)
            (d / "tower.mtl").write_text(MTL)
            (d / "p.json").write_text(PALETTE)
            out = d / "tower.nbt"
            run = subprocess.run([sys.executable, "-I", str(HERE / "mesh_to_blocks.py"), str(d / "tower.obj"),
                                  "--palette", str(d / "p.json"), "--scale", "1", "--fill", "shell", "--carve",
                                  "--out", str(out), "--preview", str(d / "tower.png")],
                                 capture_output=True, text=True)
            self.assertEqual(run.returncode, 0, run.stderr)
            self.assertTrue((d / "tower.png").exists())
            root = templates.read_nbt(out.read_bytes())
            names = [root["palette"][b["state"]]["Name"] for b in root["blocks"]]
            counts = Counter(names)
            self.assertEqual(root["size"][1], 14)  # 14 tall, cropped to its blocks
            self.assertEqual(min(b["pos"][1] for b in root["blocks"]), 0)  # the base is y 0
            self.assertGreater(counts["minecraft:polished_diorite"], 150)  # four walls and a floor
            self.assertGreater(counts["minecraft:waxed_oxidized_cut_copper_stairs"], 10)  # the roof's slopes
            self.assertGreater(counts["minecraft:air"], 100)  # the carved inside
            walls = [b["pos"] for b in root["blocks"] if root["palette"][b["state"]]["Name"].endswith("diorite")]
            self.assertTrue(all(p[1] <= 10 for p in walls))


if __name__ == "__main__":
    unittest.main()
