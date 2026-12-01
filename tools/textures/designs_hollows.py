"""The Foxfire Hollows' designs (Exile Wilderness), drawn with pixel_style by vanilla's rules.

Foxfire: a cluster of three glowing caps of different ages on pale stems, lit from the top-left, dark gills beneath.
Foxfire cap: a huge cap's skin, deep blue-teal clumps under a lace of glowing hyphae that wraps every edge (the
lace is the contour of a smooth wrapped field, so it tiles), with a few bright knots where it thickens. Glowworm: a
larva on a silk band with three beaded threads hanging, as an item and as the entity's 16x16 sheet (body box at
uv 0,0, thread planes at uv 0,6 / 2,6 / 4,6; see GlowwormRenderer).

Ramps (families.json): foxfire 6 shades (0 gill shadow to 5 glow), foxfire_stem 4, foxfire_skin 5, glowworm_silk 4.
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, clumps, rng, stamp

# digit -> foxfire shade; g gill (shade 0); s/t/u stem light, mid, dark
FOXFIRE = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "......3443......",
    ".....245532.....",
    "....13455432....",
    "....1gggggg1....",
    "......st....23..",
    "......st...2453.",
    ".23...st...1gg1.",
    "2453..st....st..",
    "1gg1..ut....ut..",
]


def _paint(c: Canvas, art: list[str], key: dict[str, tuple[str, int]]):
    m = stamp(art)
    filled = np.zeros((N, N), bool)
    for ch, mask in m.items():
        mat, shade = key[ch]
        c.set(mask, shade, mat)
        filled |= mask
    c.clear(~filled)


GLOW_KEY = {str(d): ("foxfire", d) for d in range(1, 6)}


def foxfire(seed=301):
    """Three caps on pale stems: the tallest at the back, a younger one to the right, a button at the left."""
    c = Canvas("foxfire", 0)
    _paint(c, FOXFIRE, {**GLOW_KEY, "g": ("foxfire", 0), "s": ("foxfire_stem", 3), "t": ("foxfire_stem", 2),
                        "u": ("foxfire_stem", 1)})
    return c, None


def _wrapped_field(seed: int, passes: int) -> np.ndarray:
    f = rng(seed).random((N, N))
    for _ in range(passes):
        f = (f * 2 + np.roll(f, 1, 0) + np.roll(f, -1, 0) + np.roll(f, 1, 1) + np.roll(f, -1, 1)) / 6
    return f


def foxfire_cap(seed=302):
    """A huge cap's skin: three-shade clumps, a 1 px lace of glowing hyphae along the field's median contour (the
    pixel on the high side of each crossing, so it is one pixel wide and wraps), and bright knots where it branches."""
    c = Canvas("foxfire_skin", 2)
    c.set(np.ones((N, N), bool), clumps(seed, [1, 2, 3], [2, 4, 2]))
    f = _wrapped_field(seed + 1, 5)
    hi = f > np.quantile(f, 0.58)
    lace = hi & (~np.roll(hi, 1, 0) | ~np.roll(hi, 1, 1))
    c.set(lace, 2, "foxfire")
    near = sum(np.roll(np.roll(lace, dy, 0), dx, 1).astype(int) for dy in (-1, 0, 1) for dx in (-1, 0, 1))
    c.set(lace & (near >= 4), 4, "foxfire")
    c.shift(np.roll(lace, -1, 0) & ~lace, -1, 0)  # the skin just under a strand sits in its shadow
    return c, None


GLOWWORM = [
    "................",
    "................",
    "..tsssssssssst..",
    "...t.......t....",
    "...234555432....",
    "....1222221.....",
    "....b...b...b...",
    "....b...b...b...",
    "....d...b...b...",
    "....b...d...b...",
    "....b...b...d...",
    "....d...b...b...",
    "........d...b...",
    "............d...",
    "................",
    "................",
]
WORM_KEY = {**GLOW_KEY, "s": ("glowworm_silk", 3), "t": ("glowworm_silk", 1), "b": ("glowworm_silk", 2),
            "d": ("foxfire", 5)}


def glowworm(seed=303):
    """The item: a larva glowing under its silk band, three beaded threads hanging."""
    c = Canvas("glowworm_silk", 0)
    _paint(c, GLOWWORM, WORM_KEY)
    return c, None


def glowworm_entity(seed=304):
    """The entity sheet. Body box 1x1x4 at uv (0,0): its faces fill x 0-9, y 0-4. Threads (1 wide, 0 deep) at uv
    (0,6), (2,6), (4,6), 9, 7 and 8 long: front and back faces side by side. Threads are faint silk with a glowing
    bead every third pixel, a little translucent."""
    c = Canvas("foxfire", 3)
    body = np.zeros((N, N), bool)
    body[0:5, 0:10] = True
    c.set(body, clumps(seed, [3, 4, 5], [2, 3, 1], grain=0))
    c.set(body & (np.arange(N)[:, None] == 4), 2)  # the sides read darker than the glowing back
    threads = np.zeros((N, N), bool)
    for i, length in enumerate((9, 7, 8)):
        threads[6:6 + length, i * 2:i * 2 + 2] = True
    c.set(threads, 2, "glowworm_silk")
    beads = threads & ((np.arange(N)[:, None] - 6) % 3 == 2)
    c.set(beads, 5, "foxfire")
    c.clear(~(body | threads))
    c.alpha[threads & ~beads] = 190
    return c, None


DESIGNS = {f.__name__: f for f in (foxfire, foxfire_cap, glowworm, glowworm_entity)}
