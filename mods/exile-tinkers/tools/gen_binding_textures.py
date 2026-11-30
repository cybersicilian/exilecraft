"""16x16 item sprites for the hand-made bindings: plant fibre, cordage, bark strip, rawhide strip.

Run from the repo root: python3 mods/exile-tinkers/tools/gen_binding_textures.py [--check]

Drawn by the pack's cohesion rules (tools/textures/README.md): shared ramps from tools/textures/palette.json
(foliage, rope, wood, leather with parchment for the scraped flesh side), each silhouette lit from the top-left by
sprite_kit.dome_shade and rimmed in its own material's darkest shades, no outline, no dithering. Long shapes run
bottom-left to top-right like vanilla's tools, so their lit and shadow sides fall on the top-left and bottom-right.
They sit beside the loose_* stones in the same folder as one set.
"""
from __future__ import annotations

import io
import json
import os
import sys

import numpy as np

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../.."))
sys.path.insert(0, os.path.join(ROOT, "tools/textures"))
from pixel_style import N, Canvas, path  # noqa: E402
from sprite_kit import Mask, dome_shade  # noqa: E402

OUT = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources/assets/exile_tinkers/textures/item")
with open(os.path.join(ROOT, "tools/textures/palette.json")) as f:
    RAMPS: dict[str, list[str]] = json.load(f)["ramps"]

Y, X = np.mgrid[0:N, 0:N]


def blank(material: str) -> Canvas:
    c = Canvas(material, 0)
    c.alpha[:] = 0
    return c


def put(c: Canvas, m: Mask, material: str, shade: int) -> None:
    c.mat[m], c.idx[m], c.alpha[m] = material, shade, 255


def at(points: list[tuple[int, int]]) -> Mask:
    m = np.zeros((N, N), bool)
    for x, y in points:
        m[y, x] = True
    return m


def thick(points: list[tuple[int, int]]) -> Mask:
    """A 2 px stroke along a bottom-left to top-right polyline (the pixel to the right of each step)."""
    m = path(points)
    return m | np.roll(m, 1, 1)


# ---------------------------------------------------------------- plant fibre: a sheaf of blades, tied, fanned

# Blades from their cut end to their tip through the waist, outer ones first so the middle ones lie on top; the
# tips flagged True dry to straw.
BLADES = [
    ([(1, 15), (6, 9), (1, 2)], False),
    ([(13, 15), (9, 9), (14, 2)], True),
    ([(4, 15), (6, 9), (3, 0)], True),
    ([(10, 15), (8, 9), (11, 0)], False),
    ([(8, 13), (7, 9), (6, 0)], False),
    ([(7, 15), (7, 9), (9, 1)], False),
]


def plant_fibre() -> Canvas:
    c = blank("foliage")
    for k, (pts, dry) in enumerate(BLADES):
        m = thick(pts)
        dome_shade(c, m, "foliage", 11 + k, (0, 5), grain=0, noise=0.2, height=0.4)
        if dry:
            tip = m & (Y <= min(y for _, y in pts) + 2)
            c.mat[tip] = "rope"
            c.idx[tip] = np.clip(c.idx[tip], 2, 4)
    tie = (Y >= 8) & (Y <= 10) & (X >= 5) & (X <= 10) & (c.alpha > 0)
    tie |= at([(4, 9), (11, 9)])
    dome_shade(c, tie, "rope", 9, (0, 5), grain=0, noise=0.0, height=0.6)
    c.idx[(Y == 9) & tie & (X % 3 == 1)] = 2  # the twist in the tie
    return c


# ---------------------------------------------------------------- cordage: a coil of twisted cord with a tail

def cordage() -> Canvas:
    """Two turns of cord seen from above, a groove between them, the twist's lays slanting across each turn."""
    c = blank("rope")
    r = np.hypot(X - 7.0, Y - 7.0)
    outer, inner = (r >= 4.6) & (r < 6.5), (r >= 2.3) & (r < 4.5)
    tail = thick([(9, 12), (12, 13), (14, 14)]) & ~(r < 6.5)
    dome_shade(c, outer | inner | tail, "rope", 5, (0, 5), grain=1, noise=0.1, height=0.5, flat=0.3)
    ang = np.arctan2(Y - 7.0, X - 7.0)
    for turn, k, r0 in ((outer, 6, 4.6), (inner, 4, 2.3)):
        t = (ang * k / np.pi + (r - r0) * 0.5) % 1
        groove, ridge = turn & (t < 0.3), turn & (t >= 0.3) & (t < 0.6)
        c.idx[groove] = np.maximum(c.idx[groove] - 2, 0)
        c.idx[ridge] = np.minimum(c.idx[ridge] + 1, 5)
    put(c, at([(14, 14)]), "rope", 3)  # the frayed end
    put(c, at([(15, 15), (15, 13)]), "rope", 1)
    return c


# ---------------------------------------------------------------- bark strip: a curled strip, rough out, pale in

def bark_strip() -> Canvas:
    """A broad strip of bark, cupped: the pale inner face shows along its lit edge, rough outer bark below, the
    upper end curling back."""
    c = blank("wood")
    u, v = X + Y - 15, X - Y  # u across the strip (negative toward the light), v along it
    strip = (u >= -3) & (u <= 3) & (np.abs(v) <= 10) & ~((np.abs(v) >= 9) & (np.abs(u) >= 2)) \
        & ~((np.abs(v) == 10) & (u != 0) & (u != -1))
    dome_shade(c, strip, "wood", 7, (0, 4), grain=1, noise=0.4, height=0.2, flat=0.4)
    inner = strip & (u <= -2)
    c.idx[inner] = np.where(u[inner] == -3, 5, 4)
    c.idx[strip & (u == -1)] = 1  # the cup's lip throws a shadow on the outer bark
    for off, ph in ((1, 0), (2, 4)):  # fissures, broken
        fis = strip & (u == off) & (((v + ph) % 7) < 3) & (np.abs(v) < 8)
        c.idx[fis] = 1
    curl = at([(12, 0), (13, 0), (11, 1), (12, 1), (13, 1), (14, 1), (12, 2), (13, 2), (14, 2)])
    put(c, curl, "wood", 5)
    put(c, at([(12, 0), (11, 1)]), "wood", 6)
    put(c, at([(14, 2), (14, 3), (13, 2)]), "wood", 2)
    put(c, at([(15, 2)]), "wood", 0)
    return c


# ---------------------------------------------------------------- rawhide strip: a folded strap of hide

# Hide shades from tanned leather in shadow to scraped, parchment-pale flesh side in the light.
RAMPS["rawhide"] = RAMPS["leather"][1:] + [RAMPS["parchment"][3], RAMPS["parchment"][5]]

STRAP = [  # three runs of strap folded back on themselves ('r', 'l' the folds behind), a loose tail ('t')
    "................",
    "................",
    "....AAAAAA......",
    "...AAAAAAAAAA...",
    "...AAAAAAAAAArr.",
    "....AAAAAAAAArr.",
    "............rr..",
    "..lBBBBBBBBBBr..",
    ".llBBBBBBBBBBB..",
    ".llBBBBBBBBBB...",
    ".ll..BBBBB......",
    ".lCCCCCCCCtt....",
    "..CCCCCCCCCtt...",
    "...CCCCCCCCttt..",
    "..........ttt...",
    "................",
]


def rawhide_strip() -> Canvas:
    c = blank("rawhide")
    for k, ch in enumerate("rltABC"):
        m = np.array([[x == ch for x in row] for row in STRAP])
        hi = 4 if ch in "rl" else 6  # the folds sit behind, in shadow
        dome_shade(c, m, "rawhide", 21 + k, (0, hi), grain=1, noise=0.25, height=0.3, flat=0.3)
    return c


SPRITES = {"plant_fibre": plant_fibre, "cordage": cordage, "bark_strip": bark_strip, "rawhide_strip": rawhide_strip}


def render_all() -> dict[str, bytes]:
    out = {}
    for name, make in SPRITES.items():
        buf = io.BytesIO()
        make().render(RAMPS).save(buf, "PNG")
        out[name] = buf.getvalue()
    return out


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    for name, data in render_all().items():
        p = os.path.join(OUT, name + ".png")
        if check:
            if not os.path.exists(p) or open(p, "rb").read() != data:
                stale.append(name)
            continue
        with open(p, "wb") as f:
            f.write(data)
    if stale:
        print("stale:", ", ".join(stale))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
