#!/usr/bin/env python3
"""The Caretaker's entity texture and its glow, drawn from scratch by vanilla's rules from palette.json's ramps.

    python3 tools/textures/caretaker.py            # write caretaker.png and caretaker_glow.png
    python3 tools/textures/caretaker.py --check    # exit 1 if they are stale

Every box of CaretakerModel (128 x 64) is painted through its box-UV regions, so BOXES matches the model's `texOffs`
and `addBox` sizes: change both together. Faces are clumpy noise over a material's middle shades, lit on the top row
and left column, dark on the bottom row; tops are a shade lighter and undersides two darker. Copper runs green from
the top edges down in streaks, iron rusts from the bottom up. The glow holds only the one good lens and the last coals.
"""
from __future__ import annotations

import argparse
import io
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "..", "mods", "exile-frontier", "src", "main", "resources", "assets", "exile_frontier",
                   "textures", "entity")
W, H = 128, 64
RGBA = tuple[int, int, int, int]
Box = tuple[int, int, int, int, int]

# name: (u, v, width, height, depth), material
BOXES: dict[str, tuple[Box, str]] = {
    "boiler": ((0, 0, 10, 12, 8), "copper"), "band": ((64, 0, 11, 2, 9), "brass"),
    "door": ((36, 0, 6, 5, 1), "cast_iron"), "gauge": ((36, 6, 3, 3, 1), "brass"),
    "tank": ((80, 33, 7, 8, 3), "cast_iron"), "pipe": ((102, 33, 1, 9, 2), "copper"),
    "stack": ((52, 0, 3, 9, 3), "cast_iron"), "cap": ((36, 10, 4, 2, 4), "brass"),
    "neck": ((52, 12, 3, 3, 3), "cast_iron"), "head": ((0, 20, 8, 6, 7), "copper"),
    "dome": ((30, 20, 6, 2, 5), "copper"), "lens": ((30, 27, 3, 3, 1), "brass"),
    "jaw": ((38, 27, 6, 2, 3), "cast_iron"), "shoulder": ((64, 12, 4, 4, 4), "brass"),
    "arm": ((80, 12, 2, 7, 2), "cast_iron"), "forearm": ((88, 12, 3, 6, 3), "copper"),
    "claw": ((100, 12, 1, 4, 2), "cast_iron"), "stub": ((106, 12, 2, 4, 2), "cast_iron"),
    "cable": ((114, 12, 1, 6, 1), "ink"), "hip": ((64, 22, 10, 2, 6), "cast_iron"),
    "leg": ((0, 33, 4, 8, 4), "cast_iron"), "foot": ((16, 33, 5, 3, 7), "cast_iron"),
    "thigh": ((44, 33, 4, 4, 4), "brass"), "peg": ((60, 33, 2, 5, 2), "copper"),
    "pegfoot": ((68, 33, 3, 1, 3), "cast_iron"),
}


def ramps() -> dict[str, list[RGBA]]:
    with open(os.path.join(HERE, "palette.json")) as f:
        raw = json.load(f)["ramps"]
    return {k: [(int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), 255) for c in v] for k, v in raw.items()}


def regions(box: Box) -> dict[str, tuple[int, int, int, int]]:
    """Minecraft's box UV: each face's (x, y, width, height) on the sheet. East is the face at the box's -x."""
    u, v, w, h, d = box
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "east": (u, v + d, d, h),
            "north": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}


def noise(rng: np.random.Generator, w: int, h: int) -> np.ndarray:
    """Clumpy noise in 0..1: coarse values smoothed once, so shades sit in patches, not salt."""
    c = rng.random((h + 2, w + 2))
    return (c[:-2, 1:-1] + c[2:, 1:-1] + c[1:-1, :-2] + c[1:-1, 2:] + 2 * c[1:-1, 1:-1]) / 6


def runs(rng: np.random.Generator, w: int, longest: int) -> np.ndarray:
    """How far a stain runs down (or creeps up) each column: neighbours differ by little, so it reads as a streak."""
    out, at = np.zeros(w, dtype=int), int(rng.integers(0, longest + 1))
    for i in range(w):
        out[i] = at
        at = int(np.clip(at + rng.choice([-2, -1, 0, 0, 1, 1]), 0, longest))
    return out


class Sheet:
    def __init__(self) -> None:
        self.px = np.zeros((H, W, 4), dtype=np.uint8)
        self.glow = np.zeros((H, W, 4), dtype=np.uint8)
        self.r = ramps()

    def put(self, x: int, y: int, material: str, shade: int, glows: bool = False) -> None:
        self.px[y, x] = self.r[material][shade]
        if glows:
            self.glow[y, x] = self.r[material][shade]

    def face(self, name: str, side: str) -> tuple[int, int, int, int]:
        return regions(BOXES[name][0])[side]

    def plate(self, name: str) -> None:
        """A whole box in its material: clumps, the lit and shaded edges, and what the years did to it."""
        box, material = BOXES[name]
        rng = np.random.default_rng(sum(ord(c) * (i + 7) for i, c in enumerate(name)))
        top = len(self.r[material]) - 1
        base = {"copper": 2, "brass": 3, "cast_iron": 3, "ink": 1}[material]
        for side, (x, y, w, h) in regions(box).items():
            lift = {"top": 1, "bottom": -2, "north": 0, "east": 0, "west": -1, "south": -1}[side]
            n = noise(rng, w, h)
            idx = base + lift + (n > 0.62).astype(int) - (n < 0.36).astype(int)
            upright = side not in ("top", "bottom")
            if upright and h > 1:
                idx[0, :] += 1
                idx[-1, :] -= 1
                if w > 2:
                    idx[:, 0] += 1
                    idx[:, -1] -= 1
            idx = np.clip(idx, 0, top)
            # Verdigris lies on copper's tops and runs down its sides; rust creeps up iron from its foot (copper's
            # own darkest browns); brass only dulls green along its under-edge.
            green = runs(rng, w, max(1, h // 3)) if upright else np.full(w, h if side == "top" else 0)
            rust = runs(rng, w, max(1, h // 4)) if upright else np.full(w, h if side == "bottom" else 0)
            for j in range(h):
                for i in range(w):
                    mat, shade = material, int(idx[j, i])
                    if material == "copper" and (j < green[i] and (upright or n[j, i] > 0.42)):
                        mat, shade = "verdigris", int(np.clip(shade - (0 if upright else 1), 1, 4))
                    elif material == "cast_iron" and h - 1 - j < rust[i] and h > 2:
                        mat, shade = "copper", int(np.clip(shade - 1, 0, 2))
                    elif material == "brass" and upright and h > 2 and j == h - 1 and rust[i]:
                        mat, shade = "verdigris", 1
                    self.put(x + i, y + j, mat, shade)

    def rivets(self, name: str, side: str, step: int, rows: tuple[int, ...], material: str, shade: int) -> None:
        x, y, w, h = self.face(name, side)
        for j in rows:
            for i in range(1, w - 1, step):
                self.put(x + i, y + (j % h), material, shade)


def draw() -> Sheet:
    s = Sheet()
    for name in BOXES:
        s.plate(name)
    for side in ("north", "east", "west", "south"):
        s.rivets("boiler", side, 3, (-2,), "copper", 5)
        s.rivets("band", side, 3, (0,), "brass", 6)
    # A seam down the middle of the boiler's sides and back.
    for side in ("east", "west", "south"):
        x, y, w, h = s.face("boiler", side)
        for j in range(1, h - 1):
            s.put(x + w // 2, y + j, "copper", 0)
    # A plate gone from its right side: dark, with a brass cog stopped inside.
    x, y, w, h = s.face("boiler", "east")
    for j in range(6, 11):
        for i in range(2, 6):
            s.put(x + i, y + j, "ink", 0)
    for i, j, k in ((3, 7, 4), (4, 7, 3), (2, 8, 3), (5, 8, 2), (2, 9, 3), (5, 9, 2), (3, 10, 2), (4, 10, 2),
                    (3, 8, 5), (4, 9, 3)):
        s.put(x + i, y + j, "brass", k)
    # Soot over the grate, and the grate itself: an iron frame, slots, the last coals at the bottom.
    x, y, w, h = s.face("boiler", "north")
    for i in range(2, 8):
        s.put(x + i, y + 5, "cast_iron", 1 if i % 2 else 0)
    x, y, w, h = s.face("door", "north")
    for j in range(h):
        for i in range(w):
            frame = j in (0, h - 1) or i in (0, w - 1)
            s.put(x + i, y + j, "cast_iron" if frame or i % 2 else "ink", 4 if j == 0 else 3 if frame else 2 if i % 2 else 0)
    for i, k in ((2, 1), (4, 2)):
        s.put(x + i, y + 3, "ember", k, glows=True)
    s.put(x + 4, y + 2, "ember", 0, glows=True)
    # The gauge: a pale dial, its needle on the stop, its glass cracked across.
    x, y, w, h = s.face("gauge", "north")
    for j in range(h):
        for i in range(w):
            s.put(x + i, y + j, "parchment", 4 if j < 2 else 3)
    s.put(x, y + 2, "ink", 1)
    s.put(x + 1, y + 1, "ink", 1)
    s.put(x + 2, y, "glass", 4)
    # The helmet: rivets round its rim, a socket where the right lens was, a crack running up from it.
    for side in ("north", "east", "west", "south"):
        s.rivets("head", side, 3, (-1,), "brass", 5)
    x, y, w, h = s.face("head", "north")
    for j in range(1, 5):
        for i in range(0, 4):
            rim = j in (1, 4) or i in (0, 3)
            s.put(x + i, y + j, "brass" if rim else "ink", (4 if j == 1 else 2) if rim else 0)
    s.put(x + 3, y + 1, "ink", 0)
    s.put(x + 3, y, "ink", 0)
    x, y, w, h = s.face("dome", "north")
    s.put(x + 2, y + h - 1, "ink", 0)
    # The good lens: a brass bezel round amber glass, hottest up and to the left.
    x, y, w, h = s.face("lens", "north")
    for j in range(h):
        for i in range(w):
            s.put(x + i, y + j, "ember", {0: 4, 1: 3, 2: 3, 3: 2, 4: 2}[i + j], glows=True)
    s.put(x, y, "ember", 5, glows=True)
    for side in ("top", "bottom", "east", "west"):
        x, y, w, h = s.face("lens", side)
        for j in range(h):
            for i in range(w):
                s.put(x + i, y + j, "brass", 5 if side == "top" else 2)
    # The jaw: a grille.
    x, y, w, h = s.face("jaw", "north")
    for i in range(w):
        s.put(x + i, y, "cast_iron", 4)
        s.put(x + i, y + 1, "ink" if i % 2 else "cast_iron", 0 if i % 2 else 2)
    # Straps round the tank, hoops on the chimney, a soot-black mouth.
    for side in ("east", "west", "south"):
        x, y, w, h = s.face("tank", side)
        for i in range(w):
            for j in (1, 6):
                s.put(x + i, y + j, "brass", 3 if i else 4)
    for side in ("north", "east", "west", "south"):
        x, y, w, h = s.face("stack", side)
        for i in range(w):
            s.put(x + i, y + 5, "brass", 3)
    x, y, w, h = s.face("cap", "top")
    for j in range(1, 3):
        for i in range(1, 3):
            s.put(x + i, y + j, "ink", 0)
    # The torn arm and its cable: bright broken copper at both ends.
    x, y, w, h = s.face("stub", "bottom")
    for j in range(h):
        for i in range(w):
            s.put(x + i, y + j, "copper", 5 if (i + j) % 2 else 3)
    for side in ("north", "east", "west", "south"):
        x, y, w, h = s.face("cable", side)
        s.put(x, y + h - 1, "copper", 5)
        s.put(x, y + h - 2, "copper", 3)
    # Bolts at the joints.
    for side in ("east", "west"):
        x, y, w, h = s.face("shoulder", side)
        for i, j, k in ((1, 1, 6), (2, 1, 4), (1, 2, 4), (2, 2, 1)):
            s.put(x + i, y + j, "brass", k)
        x, y, w, h = s.face("leg", side)
        s.put(x + 1, y + 4, "brass", 5)
        s.put(x + 2, y + 4, "brass", 3)
    return s


def png(a: np.ndarray) -> bytes:
    out = io.BytesIO()
    Image.fromarray(a, "RGBA").save(out, "PNG", optimize=True)
    return out.getvalue()


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true", help="exit 1 if the textures are stale")
    args = ap.parse_args()
    s, stale = draw(), []
    for name, a in (("caretaker.png", s.px), ("caretaker_glow.png", s.glow)):
        path = os.path.join(OUT, name)
        if args.check:
            if not os.path.exists(path) or not np.array_equal(np.asarray(Image.open(path).convert("RGBA")), a):
                stale.append(name)
        else:
            with open(path, "wb") as f:
                f.write(png(a))
            print("wrote", os.path.normpath(path))
    if stale:
        print("stale:", ", ".join(stale))
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
