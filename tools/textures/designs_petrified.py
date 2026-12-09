"""Petrified wood, the Stonewood Barrens' stone (#1711, docs/biomes.md): a forest turned to stone, so a stone family
with a wood grain. Drawn with pixel_style by vanilla's rules and merged into build_families.py's table.

What tells it from other stones: the grain runs through every dressed form (bricks and tiles keep it, laid like
parquet; shingles are shakes), the log keeps a stony grey bark with the rust stone showing in its fissures and the clean
cross fracture petrified logs break along, and the inside is banded rust and cream like agate. The heart of a trunk has
opal in its checks and core: that is the block that gives a specimen when broken (data/exile_wilderness/exile/
specimens/stonewood.json).

Ramps (families.json): petrified (7: 0-1 joints, 2 shadow, 3-5 faces, 6 cream highlight bands), petrified_bark
(7, the same scheme), opal (5: 0 its shadow, 4 the glint), moss (the shared 5-shade moss).
"""
from __future__ import annotations

import numpy as np

from designs import log_end, slab_frame
from pixel_style import N, Canvas, bevel, cells, clumps, courses, crack, grid, path, per_unit, rings, rng, stamp, streaks

ALL = np.ones((N, N), bool)


# ---------------------------------------------------------------- the log: bark, rings and the heart

def bark_face(seed: int, seam: str = "petrified") -> Canvas:
    """Grey stone bark in vertical ridges; the fissures between them show the rust stone (or opal, in the heart),
    lit on their left lip; one clean cross fracture with a jog, as petrified trunks break into rounds."""
    r = rng(seed)
    c = Canvas("petrified_bark", 3)
    c.set(ALL, streaks(seed, 0, [2, 3, 4, 5], [1, 4, 4, 2], run=(2, 6)))
    fiss = np.zeros((N, N), bool)
    for x in (1, 5, 9, 12):
        for y in range(N):
            fiss[y, x % N] = True
            if y in (3, 9, 13) and r.random() < 0.5:
                x += int(r.choice((-1, 1)))
                fiss[y, x % N] = True
    c.set(fiss, clumps(seed + 1, [1, 2, 3], [2, 3, 1]), "petrified")
    if seam != "petrified":  # a few glinting runs in the checks, dark opal lit at its top
        vein = fiss & (clumps(seed + 5, [0, 1], [3, 1], grain=2) == 1)
        c.set(vein, clumps(seed + 6, [0, 1, 2], [2, 3, 1]), seam)
        c.set(vein & ~np.roll(vein, 1, 0), 3)
    c.shift(np.roll(fiss, 1, 1) & ~fiss, 1, 2, 6)
    c.shift(np.roll(fiss, -1, 1) & ~fiss, -1, 1)
    fracture = path([(0, 10), (6, 10), (7, 11), (15, 11)])
    c.set(fracture, 0, "petrified_bark")
    c.shift(np.roll(fracture, -1, 0) & ~fracture & (c.mat == "petrified_bark"), 1, 2, 6)
    return c


def petrified_log(seed=1711):
    return bark_face(seed), None


def ring_end(seed: int, core: str | None = None) -> Canvas:
    """A sawn round: growth rings turned to rust and cream bands (agate-like, one cream band in three), a bark rim,
    and a radial check from the pith to the bark. With a core material, the pith and the check hold it (opal)."""
    c = log_end("petrified", seed, "petrified_bark", 6.5)
    k = np.floor(rings(7.5, 7.5, p=8)).astype(int)
    inner = c.mat == "petrified"
    c.set(inner & (k % 3 == 1), 6)
    c.set(inner & (k % 3 == 2), 2)
    check = path([(8, 8), (11, 11), (12, 14)])
    c.set(check & inner, 1)
    c.shift(np.roll(check, 1, 1) & ~check & inner, 1, 2, 6)
    if core:
        d = rings(7.5, 7.5, p=3)
        c.set(d < 2.2, clumps(seed + 4, [0, 1, 2], [1, 2, 2]), core)
        c.idx[6, 6] = 3
    return c


def petrified_log_top(seed=1712):
    return ring_end(seed), None


def petrified_heart(seed=1713):
    """The trunk's heart: the same bark, its fissures glinting with opal."""
    return bark_face(seed, seam="opal"), None


def petrified_heart_top(seed=1712):
    return ring_end(seed, core="opal"), None


# ---------------------------------------------------------------- dressed stone: the grain stays

def stony(grain: np.ndarray, seed: int) -> np.ndarray:
    """Grain broken by stone's clumps, so a dressed face reads as rock with a grain, not as a board."""
    return np.clip(grain + clumps(seed, [-1, 0, 1], [1, 4, 1]), 2, 5)


def grained_units(label: np.ndarray, joint: np.ndarray, seed: int, across=lambda u: True, lo=2) -> Canvas:
    """Units filled with stony grain (horizontal where across(unit), else vertical), each a step lighter or darker
    than the next, lit from the top-left; joints the darkest two shades."""
    c = Canvas("petrified", 1)
    h = stony(streaks(seed, 1, [3, 4], [3, 2], run=(3, 8)), seed + 21)
    v = stony(streaks(seed + 1, 0, [3, 4], [3, 2], run=(3, 8)), seed + 22)
    for u in np.unique(label[label > 0]):
        m = label == u
        c.set(m, h if across(int(u)) else v)
    per_unit(c, label, seed + 7)
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=lo, hi=6)
    c.set(joint, clumps(seed + 3, [0, 1], [2, 5]))
    return c


BRICKS = [(4, [8, 8], 0), (4, [8, 8], 4), (4, [8, 8], 0), (4, [8, 8], 4)]


def bricks_face(seed: int) -> Canvas:
    return grained_units(*courses(BRICKS), seed)


def petrified_wood_bricks(seed=1720):
    return bricks_face(seed), None


def cracked_petrified_wood_bricks(seed=1720):
    c = bricks_face(seed)
    crack(c, [(1, 0), (2, 2), (4, 2), (5, 3)], groove=1)
    crack(c, [(10, 8), (11, 10), (13, 10), (13, 12)], groove=1)
    crack(c, [(6, 13), (5, 14)], groove=1)
    return c, None


def mossy_petrified_wood_bricks(seed=1720):
    """The bricks with moss creeping out of the joints and over the brick tops beneath them."""
    c = bricks_face(seed)
    _, joint = courses(BRICKS)
    near = joint | np.roll(joint, 1, 0) | np.roll(joint, -1, 1)
    grow = (clumps(seed + 11, [0, 1], [3, 2], grain=2) == 1) & near
    c.set(grow, clumps(seed + 12, [1, 2, 3, 4], [2, 3, 3, 1]), "moss")
    c.set(grow & joint & ~np.roll(grow, 1, 0), 0)
    return c, None


def petrified_wood_tiles(seed=1730):
    """Square tiles laid like parquet: the grain turns a quarter in each tile against its neighbours."""
    label, joint = grid(8)
    return grained_units(label, joint, seed, across=lambda u: u in (1, 4)), None


# Shakes: split wooden roof shingles in stone. Courses of four rows, shakes offset by half; vertical grain.
SHAKES = [(4, [4, 5, 3, 4], 0), (4, [5, 3, 4, 4], 2), (4, [4, 4, 5, 3], 1), (4, [3, 5, 4, 4], 3)]


def petrified_wood_shingles(seed=1740):
    label, joint = courses(SHAKES)
    c = grained_units(label, joint, seed, across=lambda u: False)
    under = np.roll(joint, -1, 0) & ~joint  # the butt of the shake above shades the course beneath
    c.shift(under, -1, 2)
    return c, None


def petrified_wood_pillar(seed=1750):
    """A dressed shaft: vertical grain between three shallow flutes, a plain band at head and foot."""
    c = Canvas("petrified", 4)
    c.set(ALL, streaks(seed, 0, [3, 4, 5], [2, 5, 2], run=(3, 8)))
    for x in (4, 8, 12):
        c.set(path([(x, 2), (x, 13)]), 2)
        c.shift(path([(x - 1, 2), (x - 1, 13)]), 1, 2, 6)
    band = np.zeros((N, N), bool)
    band[[0, 1, 14, 15], :] = True
    c.set(band, clumps(seed + 2, [4, 5], [3, 1]))
    c.idx[0, :] = 6
    c.idx[1, :] = 3
    c.idx[14, :] = 5
    c.idx[15, :] = 1
    c.idx[:, 0] = np.maximum(c.idx[:, 0], 5)
    c.idx[:, N - 1] = np.minimum(c.idx[:, N - 1], 3)
    return c, None


def petrified_wood_pillar_top(seed=1751):
    """The shaft's end: a round of banded rings inside a dressed square border."""
    c = ring_end(seed)
    c.set(c.mat == "petrified_bark", clumps(seed + 1, [3, 4], [2, 3]), "petrified")
    slab_frame(c)
    return c, None


def polished_petrified_wood(seed=1760):
    """Agatized wood polished flat: wavy bands of rust and cream along the grain, broken a little, in a slab frame."""
    c = Canvas("petrified", 4)
    y, x = np.mgrid[0:N, 0:N]
    wave = y + 1.5 * np.sin(2 * np.pi * x / N) + 0.8 * np.sin(2 * np.pi * 2 * x / N + 1.3)
    band = np.floor(wave / 2).astype(int) % 6
    shades = np.array([4, 5, 4, 3, 5, 6])[band]
    c.set(ALL, shades + clumps(seed, [-1, 0, 0, 0], [1, 3, 3, 3]))
    c.idx = np.clip(c.idx, 2, 6)
    slab_frame(c)
    return c, None


def cut_petrified_wood(seed=1770):
    """Create's cut stone in this stone: two long ashlar courses with offset seams and level grain."""
    label, joint = courses([(8, [16], 0), (8, [16], 8)])
    return grained_units(label, joint, seed), None


def cobbled_petrified_wood(seed=1780):
    """Broken chunks: each its own piece of trunk, grain at its own angle, some still wearing bark."""
    label, border = cells(seed, 9)
    c = Canvas("petrified", 3)
    h = streaks(seed, 1, [3, 4, 5], [2, 4, 2], run=(2, 5))
    v = streaks(seed + 1, 0, [3, 4, 5], [2, 4, 2], run=(2, 5))
    r = rng(seed + 2)
    for u in np.unique(label[label > 0]):
        m = label == u
        c.set(m, h if r.random() < 0.5 else v, "petrified_bark" if r.random() < 0.3 else "petrified")
    per_unit(c, label, seed + 7)
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=2, hi=6)
    c.set(border, clumps(seed + 3, [0, 1], [3, 4]))
    return c, None


# A fern frond carved in relief, the fossil a petrified forest keeps: 'r' the rachis, 'l' the leaflets.
FROND = [
    "................",
    ".......r........",
    "......lrl.......",
    ".....l.r.l......",
    "....ll.r.ll.....",
    "......lrl.......",
    "....ll.r.ll.....",
    "...l...r...l....",
    ".....llrll......",
    "...ll..r..ll....",
    "..l....r....l...",
    "....lllrlll.....",
    "..ll...r...ll...",
    ".......r........",
    "......r.........",
    "................",
]


def chiseled_petrified_wood(seed=1790):
    """A sunk panel in a polished slab with a fern carved in relief, lit top-left, casting down-right."""
    c, _ = polished_petrified_wood(seed)
    m = stamp(FROND)
    raised = m["r"] | m["l"]
    field = np.zeros((N, N), bool)
    field[2:N - 2, 2:N - 2] = True
    c.set(field & ~raised, clumps(seed + 2, [2, 3], [4, 1]), "petrified")
    c.idx[1, 1:N - 1] = 2  # the panel's sunk rim: shadow above and left, lit below and right
    c.idx[1:N - 1, 1] = 2
    c.idx[N - 2, 2:N - 1] = 5
    c.idx[2:N - 1, N - 2] = 5
    c.set(m["l"], 5)
    c.set(m["l"] & ~np.roll(m["l"], 1, 1), 6)
    c.set(m["r"], 6)
    c.set(np.roll(np.roll(raised, 1, 0), 1, 1) & field & ~raised, 1)
    return c, None


DESIGNS = {f.__name__: f for f in (
    petrified_log, petrified_log_top, petrified_heart, petrified_heart_top, petrified_wood_bricks,
    cracked_petrified_wood_bricks, mossy_petrified_wood_bricks, petrified_wood_tiles, petrified_wood_shingles,
    petrified_wood_pillar, petrified_wood_pillar_top, polished_petrified_wood, cut_petrified_wood,
    cobbled_petrified_wood, chiseled_petrified_wood)}
