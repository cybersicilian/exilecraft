"""What the sculpted multiblock families share (#2550): a sculpt's parts, the control plate, whole cells.

A family module here (kiln.py, bloomery.py, greenhouse.py, curing_chamber.py) has `FAMILY` (the definitions it
sculpts: an id, or a prefix ending in "_"), `ACT` (written into a definition that has none, or None) and
`sculpt(pattern) -> Sculpt`. Each size of a machine is one design read off its definition's pattern, so every size
fits its frame. Parts are in blocks in the pattern's frame (tools/blender/sculpt.py's Part): x the column, y the layer
(bottom first), z the row, the front to the south (+z). Kept cells are real blocks: nothing is drawn over them.
run.py builds each in Blender, reads the models back out of the meshes, draws them at scale (FormLook.Body) and writes
the form block's look keys into the definition and into forms.json.
"""
from __future__ import annotations

import sys
from dataclasses import dataclass, field
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "tools/blender"))
sys.path.insert(0, str(ROOT / "tools/multiblocks"))
from sculpt import Part, octagon  # noqa: E402,F401
from formed_models import Pattern  # noqa: E402

Vec3 = tuple[float, float, float]
PX = 1 / 16


def sheet(era: str):
    """Tile name -> texture ref in the era's formed sheet."""
    return lambda tile: f"exile_core:formed/{era}/{tile}"


@dataclass
class Signature:
    part: str
    shape: Part
    pivot: Vec3              # blocks, pattern frame
    axis: str
    motion: str
    swing: float = 0
    cycle: str | None = None


@dataclass
class Dressing:
    suffix: str
    shape: Part
    opts: dict               # when, level/of/base (base in blocks), slide/axis/step, lit


@dataclass
class Sculpt:
    era: str
    body: Part
    signature: Signature | None = None
    dress: list[Dressing] = field(default_factory=list)


def plaque(part: Part, cell: Vec3, face: str, plate: str, rim: str) -> None:
    """The control plate: the era's plate tile on the cell's face, in a rim a texel proud."""
    x, y, z = cell
    out = {"south": (0, 0, 1), "north": (0, 0, -1), "east": (1, 0, 0), "west": (-1, 0, 0)}[face]
    d = PX
    if out[2]:
        zf = z + 1 if out[2] > 0 else z
        part.box((x + 1 * PX, y + 2 * PX, zf), (x + 15 * PX, y + 14 * PX, zf + out[2] * d * 0.5), plate)
        for (a, b, c, e) in ((0, 2, 1, 14), (15, 2, 16, 14), (0, 14, 16, 16), (0, 1, 16, 2)):
            part.box((x + a * PX, y + b * PX, zf), (x + c * PX, y + e * PX, zf + out[2] * d), rim)
    else:
        xf = x + 1 if out[0] > 0 else x
        part.box((xf, y + 2 * PX, z + 1 * PX), (xf + out[0] * d * 0.5, y + 14 * PX, z + 15 * PX), plate)
        for (a, b, c, e) in ((0, 2, 1, 14), (15, 2, 16, 14), (0, 14, 16, 16), (0, 1, 16, 2)):
            part.box((xf, y + b * PX, z + a * PX), (xf + out[0] * d, y + e * PX, z + c * PX), rim)


def cubes(part: Part, p: Pattern, cells: list, tex: dict, solid: set) -> None:
    """Whole cells, leaving out the faces against another cell of `solid`."""
    steps = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "down": (0, -1, 0), "up": (0, 1, 0)}
    for c in cells:
        skip = tuple(f for f, s in steps.items() if (c[0] + s[0], c[1] + s[1], c[2] + s[2]) in solid)
        if len(skip) < 6:
            part.box(c, (c[0] + 1, c[1] + 1, c[2] + 1), tex, skip=skip)


def replaced(p: Pattern, keys: str) -> list:
    return [c for c in p.cells(keys) if p.key(c) not in p.keep]


def rect_ring(x0: float, z0: float, x1: float, z1: float, t: float):
    """The four sides of a rectangle as (lo, hi) footprints `t` deep, corners once."""
    return [((x0, z0), (x1, z0 + t)), ((x0, z1 - t), (x1, z1)), ((x0, z0 + t), (x0 + t, z1 - t)), ((x1 - t, z0 + t), (x1, z1 - t))]
