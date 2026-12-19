"""The box-model kit the sea creatures are built with (tools/textures/sea_creatures.py): parts, boxes, where every
texel of a box sits on the creature, a shelf pack, and the quads tools/model-preview/raster.py draws.

General: nothing here names a creature. A model is a tree of parts; a part is a pivot, a rotation, some boxes and a
role (how the game's one model class moves it). Coordinates are Minecraft's model space: pixels, y down, the head
towards -z, the feet at y 24. A box with one side of 0 is a plane (a fin); its ``mask`` cuts its outline out of the
skin, so a fin is a fin and not a rectangle.

Texture layout is vanilla's box unwrap (ModelPart.Cube): top and bottom above, then west, north, east, south. Each
texel is handed to the painter with its place in the part and on the creature at rest, so a pattern runs unbroken
from box to box and a plane's two faces carry the same picture.
"""
from __future__ import annotations

import math
from collections.abc import Callable, Iterator
from dataclasses import dataclass, field

import numpy as np

Vec = tuple[float, float, float]
Mask = Callable[[float, float], bool]


@dataclass
class Box:
    x: float
    y: float
    z: float
    w: int
    h: int
    d: int
    key: str = "body"
    mask: Mask | None = None
    u: int = 0
    v: int = 0

    @property
    def plane(self) -> str:
        """Which axis a plane is thin along, or '' for a solid box."""
        return "x" if self.w == 0 else "y" if self.h == 0 else "z" if self.d == 0 else ""


@dataclass
class Part:
    name: str
    pivot: Vec = (0, 0, 0)
    boxes: list[Box] = field(default_factory=list)
    role: str = ""
    phase: float = 0.0
    amp: float = 0.0
    rot: Vec = (0, 0, 0)
    kids: list["Part"] = field(default_factory=list)

    def add(self, kid: "Part") -> "Part":
        self.kids.append(kid)
        return kid

    def walk(self, path: str = "") -> Iterator[tuple[str, "Part"]]:
        here = f"{path}/{self.name}" if path else self.name
        yield here, self
        for k in self.kids:
            yield from k.walk(here)


@dataclass
class Texel:
    """One pixel of a skin: where it is and what it is on."""
    box: Box
    part: Part
    face: str            # top, bottom, west, north, east, south
    px: int              # its place on the sheet
    py: int
    i: int               # its column and row on the face, and the face's size
    j: int
    fw: int
    fh: int
    p: Vec               # its centre in the part
    P: Vec               # its centre on the creature at rest
    n: Vec               # the face's normal on the creature at rest
    a: float = 0.0       # on a plane: 0..1 along and across it (see Box.mask)
    b: float = 0.0


def rotation(rot: Vec) -> np.ndarray:
    """A part's rotation as vanilla applies it: Z, then Y, then X (Quaternionf.rotationZYX)."""
    rx, ry, rz = rot
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    mx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    my = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    mz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return mz @ my @ mx


def frames(root: Part, pose: Callable[[str, Part], Vec] | None = None) -> dict[int, tuple[np.ndarray, np.ndarray]]:
    """Each part's rotation and origin on the creature, keyed by id(part); ``pose`` adds to a part's rotation."""
    out: dict[int, tuple[np.ndarray, np.ndarray]] = {}

    def go(part: Part, path: str, rot: np.ndarray, origin: np.ndarray) -> None:
        here = f"{path}/{part.name}" if path else part.name
        extra = pose(here, part) if pose else (0, 0, 0)
        own = rotation(tuple(r + e for r, e in zip(part.rot, extra)))
        r, o = rot @ own, origin + rot @ np.array(part.pivot, dtype=float)
        out[id(part)] = (r, o)
        for k in part.kids:
            go(k, here, r, o)

    go(root, "", np.eye(3), np.zeros(3))
    return out


FACES = ("top", "bottom", "west", "north", "east", "south")
NORMALS = {"top": (0, -1, 0), "bottom": (0, 1, 0), "west": (-1, 0, 0), "east": (1, 0, 0), "north": (0, 0, -1), "south": (0, 0, 1)}


def regions(b: Box) -> dict[str, tuple[int, int, int, int]]:
    """Each face's rectangle on the sheet: x, y, width, height."""
    u, v, w, h, d = b.u, b.v, b.w, b.h, b.d
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "west": (u, v + d, d, h),
            "north": (u + d, v + d, w, h), "east": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}


def point(b: Box, face: str, s: float, t: float) -> Vec:
    """The point of a face ``s`` texels along and ``t`` down its rectangle, as vanilla maps it."""
    x1, y1, z1 = b.x + b.w, b.y + b.h, b.z + b.d
    return {"top": (b.x + s, b.y, z1 - t), "bottom": (b.x + s, y1, z1 - t), "west": (b.x, b.y + t, z1 - s),
            "north": (b.x + s, b.y + t, b.z), "east": (x1, b.y + t, b.z + s), "south": (x1 - s, b.y + t, z1)}[face]


def plane_coords(b: Box, p: Vec) -> tuple[float, float]:
    """A plane's own coordinates: along z and down y for an upright fin, across x and along z for a flat one."""
    fx = (p[0] - b.x) / b.w if b.w else 0.0
    fy = (p[1] - b.y) / b.h if b.h else 0.0
    fz = (p[2] - b.z) / b.d if b.d else 0.0
    return {"x": (fz, fy), "y": (fx, fz), "z": (fx, fy)}[b.plane]


def texels(root: Part) -> Iterator[Texel]:
    """Every pixel of every box, with its place on the creature at rest."""
    where = frames(root)
    for _, part in root.walk():
        rot, origin = where[id(part)]
        for b in part.boxes:
            for face, (x0, y0, fw, fh) in regions(b).items():
                normal = tuple(rot @ np.array(NORMALS[face], dtype=float))
                for j in range(fh):
                    for i in range(fw):
                        p = point(b, face, i + 0.5, j + 0.5)
                        a, bb = plane_coords(b, p) if b.plane else (0.0, 0.0)
                        yield Texel(b, part, face, x0 + i, y0 + j, i, j, fw, fh, p, tuple(origin + rot @ np.array(p)), normal, a, bb)


def pack(root: Part) -> int:
    """Gives every box its place on the sheet (a shelf pack, tallest first); returns the sheet's size."""
    boxes = [b for _, p in root.walk() for b in p.boxes]
    for size in (32, 64, 128, 256, 512):
        x = y = shelf = 0
        ok = True
        for b in sorted(boxes, key=lambda b: (-(b.d + b.h), -(b.d + b.w))):
            bw, bh = max(2 * b.d + 2 * b.w, 1), max(b.d + b.h, 1)
            if x + bw > size:
                x, y, shelf = 0, y + shelf, 0
            if bw > size or y + bh > size:
                ok = False
                break
            b.u, b.v = x, y
            x, shelf = x + bw, max(shelf, bh)
        if ok:
            return size
    raise SystemExit("a creature's boxes do not fit a 512 sheet")


def quads(root: Part, size: int, scale: float, pose: Callable[[str, Part], Vec] | None = None,
          hidden: Callable[[Part], bool] | None = None) -> list[list[float]]:
    """The model as raster.py's quads: four corners a face, each x y z (blocks, y up) u v (0..1)."""
    where = frames(root, pose)
    out: list[list[float]] = []
    for _, part in root.walk():
        if hidden and hidden(part):
            continue
        rot, origin = where[id(part)]
        for b in part.boxes:
            for face, (x0, y0, fw, fh) in regions(b).items():
                if not fw or not fh:
                    continue
                for s, t in ((0, 0), (fw, 0), (fw, fh), (0, fh)):
                    m = origin + rot @ np.array(point(b, face, s, t))
                    out.append([-m[0] / 16 * scale, (24 - m[1]) / 16 * scale, m[2] / 16 * scale, (x0 + s) / size, (y0 + t) / size])
    return out
