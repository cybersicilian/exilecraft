"""Boxes worn on the player model: brims, collars, ponytails, ears, horns, tails. A `Shape` lists boxes on the model's
bones and paints each one's faces on a 64x64 texture, packing them into the part of it that is free. The game builds
the same boxes from the JSON (WornMesh.java); preview.py draws them here.

Bone space is the vanilla model's: pixels, y down, the face toward -z, the body's right side toward -x. The head spans
x -4..4, y -8..0, z -4..4; the body x -4..4, y 0..12, z -2..2; the right arm x -3..1 and the left -1..3, y -2..10; each
leg x -2..2, y 0..12.
"""
from __future__ import annotations

from dataclasses import dataclass, field

from skin_kit import Box, Layer, arms, clumps

BONES = ("head", "body", "right_arm", "left_arm", "right_leg", "left_leg")
ALL = ((0, 0, 64, 64),)

# For each place clothes are worn in: the bones whose base boxes are a shell of cloth and those whose overlay is a layer
# over it, and the part of the texture that leaves for the garment's own boxes. WornMesh.java has the same bones.
_LOWER = ("body", "right_leg", "left_leg")
_ARM_BONES = ("right_arm", "left_arm")
SHELL = {"head": ("head",), "chest": ("body", *_ARM_BONES), "legs": _LOWER, "feet": _LOWER[1:],
         "face": ("head",), "neck": ("body",), "hands": _ARM_BONES, "waist": _LOWER}
OVER = {"head": ("head",), "chest": BONES[1:], "legs": _LOWER, "feet": _LOWER[1:],
        "face": ("head",), "neck": ("body",), "hands": _ARM_BONES, "waist": _LOWER}
_HEAD_ROWS = (0, 0, 64, 16)
_NO_ARMS = (_HEAD_ROWS, (40, 16, 24, 16), (40, 32, 24, 16), (32, 48, 32, 16))
FREE = {"head": ((0, 16, 64, 48),), "chest": (_HEAD_ROWS, (0, 16, 16, 16), (16, 48, 16, 16)), "legs": _NO_ARMS, "feet": _NO_ARMS,
        "face": ((0, 16, 64, 48),), "neck": (_HEAD_ROWS, (0, 16, 16, 32), (40, 16, 24, 32), (0, 48, 64, 16)),
        "hands": (_HEAD_ROWS, (0, 16, 40, 32), (0, 48, 32, 16)), "waist": _NO_ARMS}


@dataclass
class Cube:
    bone: str
    at: tuple[float, float, float]
    size: tuple[int, int, int]
    uv: tuple[int, int]
    grow: tuple[float, float, float] = (0, 0, 0)
    pivot: tuple[float, float, float] = (0, 0, 0)
    turn: tuple[float, float, float] = (0, 0, 0)  # degrees about x, y, z
    sway: float = 0  # degrees it swings idly about the pivot
    stride: float | None = None  # walks as a leg would, this far (turns, 0..1) into the step: WornMesh.stride

    def json(self) -> dict:
        out = {"bone": self.bone, "at": list(self.at), "size": list(self.size), "uv": list(self.uv)}
        for k in ("grow", "pivot", "turn"):
            if any(getattr(self, k)):
                out[k] = list(getattr(self, k))
        if self.sway:
            out["sway"] = self.sway
        if self.stride is not None:
            out["stride"] = self.stride
        return out


@dataclass
class Shape:
    layer: Layer
    free: tuple = ALL
    cubes: list[Cube] = field(default_factory=list)
    _shelves: list = field(default_factory=list)  # [rect index, x, y, height]
    _used: list = field(default_factory=list)

    def _place(self, w: int, h: int) -> tuple[int, int]:
        for s in self._shelves:
            x0, y0, rw, rh = self.free[s[0]]
            if s[1] + w <= x0 + rw and h <= s[3]:
                s[1] += w
                return s[1] - w, s[2]
        for i, (x0, y0, rw, rh) in enumerate(self.free):
            top = max([s[2] + s[3] for s in self._shelves if s[0] == i], default=y0)
            if top + h <= y0 + rh and w <= rw:
                self._shelves.append([i, x0 + w, top, h])
                return x0, top
        raise ValueError("no room left on the texture")

    def cube(self, bone: str, at, size, mat: str = "cloth", seed: int = 1, shades=(1, 2, 3), weights=(1, 5, 2), lit=True,
             like: Cube | None = None, paint=None, **kw) -> Cube:
        """A box painted in a material: lit from above, its bottom row and underside darker. `like` shares a texture."""
        w, h, d = size
        if like is None:
            u, v = self._place(2 * (w + d), h + d)
            box = Box(u, v, w, h, d)
            L = self.layer
            x0, y0, W, H = box.band()
            n = clumps(seed, list(shades), list(weights), 1, shape=(H, W))
            for y in range(H):
                for x in range(W):
                    s = int(n[y, x])
                    if lit:
                        s += (y == 0) - (y == H - 1 and H > 1)
                    L.put(x0 + x, y0 + y, mat, s)
            L.fill(box.top(), mat, seed + 7, shades=(2, 3, 4) if lit else shades, weights=(1, 4, 2))
            L.fill(box.bottom(), mat, seed + 9, shades=(0, 1, 1) if lit else shades, weights=(1, 3, 1))
            if paint:
                paint(L, box)
        else:
            u, v = like.uv
        c = Cube(bone, tuple(at), tuple(size), (u, v), **{k: tuple(x) if k not in ("sway", "stride") else x for k, x in kw.items()})
        self.cubes.append(c)
        return c

    def pair(self, bones, at, size, **kw):
        """The same box on the left and the right: `at` is the right one's, mirrored in x, its turns too."""
        w = size[0]
        first = self.cube(bones[0], at, size, **kw)
        x, y, z = at
        mirrored = {k: v for k, v in kw.items() if k in ("grow", "sway")}
        if "grow" in mirrored and bones[0] != bones[1]:  # where the two overlap, their faces are not in one plane
            mirrored["grow"] = tuple(g + 0.02 for g in mirrored["grow"])
        for k in ("pivot", "turn"):
            if k in kw:
                a, b, c = kw[k]
                mirrored[k] = (-a, b, c) if k == "pivot" else (a, -b, -c)
        self.cube(bones[1], (-x - w, y, z), size, like=first, **mirrored)
        return first

    def json(self) -> list[dict]:
        return [c.json() for c in self.cubes]


HEADS = ("head", "head")
ARMS = ("right_arm", "left_arm")
LEG_BONES = ("right_leg", "left_leg")
BODIES = ("body", "body")


def arm_at(y: float) -> tuple[tuple[float, float, float], int]:
    """The right arm's corner at a height, and the width of an arm in this build."""
    w = arms()[0].w
    return (-3 if w == 4 else -2, y, -2), w


def drape(L: Layer, seed: int, boxes, mats=("cloth",)):
    """Cloth as it hangs: the noise flattened, then folds (a dark column beside a light one), shadow at each face's
    edges and toward the hem. What was painted on purpose (very dark or very light) stays."""
    import numpy as np
    r = np.random.default_rng(seed)
    for box in boxes:
        x0, y0, W, H = box.band()
        on = [[L.alpha[y0 + y, x0 + x] and L.mat[y0 + y, x0 + x] in mats for x in range(W)] for y in range(H)]
        for y in range(H):
            for x in range(W):
                if on[y][x] and 1 <= L.idx[y0 + y, x0 + x] <= 3:
                    L.idx[y0 + y, x0 + x] = 2
        faces = {"right": (0, box.d), "front": (box.d, box.w), "left": (box.d + box.w, box.d), "back": (2 * box.d + box.w, box.w)}
        for _, (start, w) in faces.items():
            for k in range(max(1, w // 4)):
                x = start + int(r.integers(0, w))
                top = int(r.integers(0, max(1, H // 2)))
                length = int(r.integers(H // 3, H))
                for y in range(top, min(H, top + length)):
                    lean = start + (x - start + (y - top) // 5) % w
                    if on[y][lean]:
                        L.shift(x0 + lean, y0 + y, -1)
                    light = start + (lean - start + 1) % w
                    if on[y][light] and L.idx[y0 + y, x0 + light] == 2:
                        L.shift(x0 + light, y0 + y, 1)
            for y in range(H):
                for x in (start, start + w - 1):
                    if on[y][x] and r.random() < 0.55 and L.idx[y0 + y, x0 + x] >= 2:
                        L.shift(x0 + x, y0 + y, -1)
