"""The looks Create's palette stones lack (#2932): cobbled, cracked bricks, mossy bricks, shingles and chiseled for
asurine, crimsite, ochrum, scorchia, scoria and veridium, and limestone's shingles. Drawn with pixel_style by vanilla's
rules, one design per look shared by every stone; each stone draws it on its own ramp (families.json palette_<stone>,
7 shades sampled from Create's natural stone: 0-1 joints, 2 shadow, 3-5 faces, 6 highlight) and its own seed, so no
two stones are the same picture recoloured. Moss is the shared 5-shade moss ramp.
"""
from __future__ import annotations

from functools import partial

import numpy as np

from designs import masonry, polished
from designs_foundry import bell_shingles
from pixel_style import N, Canvas, bevel, cells, clumps, crack, per_unit, stamp

STONES = {"asurine": 2932, "crimsite": 2940, "ochrum": 2950, "scorchia": 2960, "scoria": 2970, "veridium": 2980}
BRICKS = [(4, [8, 8], 0), (4, [8, 8], 4), (4, [8, 8], 0), (4, [8, 8], 4)]
# Cracks differ by stone: three short fissures each, as (start, bend, end) points.
CRACKS = [[(1, 0), (2, 2), (4, 2), (5, 3)], [(10, 8), (11, 10), (13, 10), (13, 12)], [(6, 13), (5, 14)],
          [(12, 1), (11, 3), (9, 3)], [(2, 9), (3, 11), (3, 13)], [(9, 13), (11, 14), (12, 15)]]


def cobbled(mat: str, seed: int):
    """Rough rounded chunks of the stone, each its own tone, lit top-left, in dark mortar."""
    label, border = cells(seed, 10)
    c = Canvas(mat, 3)
    c.set(label > 0, clumps(seed, [3, 4, 5], [2, 5, 2]))
    per_unit(c, label, seed + 7)
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=2, hi=6)
    c.set(border, clumps(seed + 3, [0, 1], [3, 4]))
    return c, None


def cracked_bricks(mat: str, seed: int):
    c, _, _ = masonry(mat, BRICKS, seed)
    k = seed % 3
    for pts in CRACKS[k:k + 3] + CRACKS[:max(0, k + 3 - len(CRACKS))]:
        crack(c, pts, groove=1)
    return c, None


def mossy_bricks(mat: str, seed: int):
    """The bricks with moss creeping out of the joints and over the brick tops beneath them."""
    c, _, joint = masonry(mat, BRICKS, seed)
    near = joint | np.roll(joint, 1, 0) | np.roll(joint, -1, 1)
    grow = (clumps(seed + 11, [0, 1], [3, 2], grain=2) == 1) & near
    c.set(grow, clumps(seed + 12, [1, 2, 3, 4], [2, 3, 3, 1]), "moss")
    c.set(grow & joint & ~np.roll(grow, 1, 0), 0)
    return c, None


def shingles(mat: str, seed: int):
    """Round-butted scales in courses, the gap under each rim the deepest shadow (the Foundry's scale layout)."""
    return bell_shingles(mat, seed)[0], None


# A carved rosette in a sunk square panel: '#' the raised petals, 'o' the boss in the middle.
ROSETTE = [
    "................",
    "................",
    "................",
    ".......##.......",
    "......####......",
    "...##..##..##...",
    "...###.##.###...",
    "....###oo###....",
    "....###oo###....",
    "...###.##.###...",
    "...##..##..##...",
    "......####......",
    ".......##.......",
    "................",
    "................",
    "................",
]


def chiseled(mat: str, seed: int):
    c = polished(mat, seed)
    m = stamp(ROSETTE)
    raised = m["#"] | m["o"]
    panel = np.zeros((N, N), bool)
    panel[2:N - 2, 2:N - 2] = True
    c.set(panel & ~raised, clumps(seed + 2, [2, 3], [3, 1]))   # the sunk field
    c.set(raised, clumps(seed + 4, [4, 5], [2, 1]))
    top = raised & ~np.roll(raised, 1, 0)
    c.set(top, 6)
    bottom = raised & ~np.roll(raised, -1, 0)
    c.set(bottom, 3)
    c.set(m["o"], 5)
    rim = np.zeros((N, N), bool)    # the panel's cut edge: lit on its bottom and right, as a sunk face is
    rim[2, 2:N - 2] = rim[2:N - 2, 2] = True
    c.set(rim, 1)
    return c, None


DESIGNS = {}
for _s, _seed in STONES.items():
    _m = f"palette_{_s}"
    DESIGNS[f"cobbled_{_s}"] = partial(cobbled, _m, _seed)
    DESIGNS[f"cracked_{_s}_bricks"] = partial(cracked_bricks, _m, _seed + 1)
    DESIGNS[f"mossy_{_s}_bricks"] = partial(mossy_bricks, _m, _seed + 1)
    DESIGNS[f"{_s}_shingles"] = partial(shingles, _m, _seed + 3)
    DESIGNS[f"chiseled_{_s}"] = partial(chiseled, _m, _seed + 4)
DESIGNS["limestone_shingles"] = partial(shingles, "palette_limestone", 2990)
