"""Designs for the ring biomes' own blocks (Exile Wilderness, docs/biomes.md "Thirteen of our own"), drawn with
pixel_style by vanilla's rules and merged into build_families.py's table.

Blackmoss Fen: peat, the fen's slow fuel (#1708): dark rust-brown bog laid down in thin layers, with pale straw
fibres of old moss and sedge caught in it and a few wet pores.

Material names refer to ramps in families.json: peat has 7 shades (0-1 pores, 2 shadow, 3-5 faces, 6 a lit lip),
peat_fibre 4 (0 its shadow side, 3 its lit end).
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, clumps, path, rng, streaks

ALL = np.ones((N, N), bool)

# Fibres: (x, y, length, slope) — short straw runs, mostly level as the bog laid them, a few tipped by roots.
FIBRES = ((1, 2, 4, 0), (10, 1, 3, 0), (12, 6, 4, 1), (4, 7, 3, 0), (7, 11, 4, 0), (14, 12, 3, -1), (2, 14, 3, 0))


def peat(seed=1708):
    """Laminated peat: level streaks of three face shades (the bog's layers), broken by soft clumps so no layer runs
    straight across; straw fibres lit at their left end with a shadow under them; dark wet pores, each with a lit
    lip above it."""
    c = Canvas("peat", 4)
    c.set(ALL, streaks(seed, 1, [3, 4, 5], [3, 6, 2], run=(3, 8)))
    soft = clumps(seed + 1, [-1, 0, 1], [2, 7, 1], grain=1)
    c.idx = np.clip(c.idx + soft, 2, 5)
    for x, y, n, slope in FIBRES:
        for k in range(n):
            px, py = (x + k) % N, (y + (k * slope) // 2) % N
            c.idx[py, px], c.mat[py, px] = (3 if k == 0 else 2 if k == 1 else 1), "peat_fibre"
            below = ((py + 1) % N, px)
            if c.mat[below] == "peat":
                c.idx[below] = 2
    r = rng(seed + 2)
    for _ in range(7):
        x, y = int(r.integers(N)), int(r.integers(N))
        if c.mat[y, x] == "peat" and c.mat[(y - 1) % N, x] == "peat":
            c.idx[y, x] = int(r.integers(0, 2))
            c.idx[(y - 1) % N, x] = 6
    return c, None


# Gorse (#3266): a waist-high tangled spiny shrub with woody lower stems, prickly olive-green shoots, and golden
# yellow pea-blossoms clustered along the upper twigs.
GORSE_WOODY = [
    [(7, 15), (6, 12), (4, 9)],
    [(8, 15), (9, 12), (11, 9)],
    [(7, 14), (8, 11)],
]
GORSE_SHOOTS = [
    [(6, 12), (3, 10), (1, 8)],
    [(5, 11), (3, 7), (2, 4)],
    [(6, 11), (5, 7), (4, 3)],
    [(7, 11), (7, 6), (6, 2)],
    [(8, 11), (9, 6), (9, 2)],
    [(9, 11), (11, 7), (12, 4)],
    [(10, 12), (13, 10), (14, 7)],
    [(4, 9), (2, 11)],
    [(11, 9), (13, 12)],
    [(7, 8), (5, 5)],
    [(8, 8), (11, 5)],
]
GORSE_BLOOMS = [  # (x, y, shape): 2-3 px bright yellow pea-blossom clusters along upper shoots
    (2, 6, ["32", "21"]),
    (4, 3, ["32", "1."]),
    (6, 2, [".3", "32", "1."]),
    (9, 2, ["32", "21"]),
    (11, 4, ["32", ".1"]),
    (13, 7, ["32", "21"]),
    (4, 8, ["23", "1."]),
    (8, 6, ["32", "21"]),
    (10, 8, ["23", "1."]),
    (1, 9, ["21"]),
]


def gorse(seed=3266):
    """Spiny gorse shrub: woody brown stems at the root branching into dense prickly dark-olive shoots, dotted
    across the crown with warm yellow gorse blossoms (uses shared oak, foliage and gorse_bloom ramps)."""
    c = Canvas("foliage", 0)
    filled = np.zeros((N, N), bool)
    r = rng(seed)
    for pts in GORSE_WOODY:
        line = path(pts)
        for y, x in zip(*np.nonzero(line)):
            c.mat[y, x] = "oak"
            c.idx[y, x] = 1 if y >= 14 else 2 if y >= 12 else 3
        filled |= line
    for pts in GORSE_SHOOTS:
        line = path(pts)
        for y, x in zip(*np.nonzero(line)):
            if not filled[y, x] or y <= 11:
                c.mat[y, x] = "foliage"
                base = 1 if y >= 12 else 2 if y >= 8 else 3 if y >= 5 else 4
                jitter = int(r.integers(0, 2)) if x <= 7 else 0
                c.idx[y, x] = min(5, base + jitter)
                filled[y, x] = True
    # Short lateral spines poking out from the shoots
    for x, y in ((2, 7), (4, 5), (5, 9), (8, 4), (10, 6), (12, 6), (13, 9), (3, 12), (12, 11)):
        c.mat[y, x], c.idx[y, x] = "foliage", 3 if x <= 7 else 2
        filled[y, x] = True
    for bx, by, art in GORSE_BLOOMS:
        for dy, row in enumerate(art):
            for dx, ch in enumerate(row):
                yy, xx = by + dy, bx + dx
                if ch != "." and 0 <= yy < N and 0 <= xx < N:
                    c.mat[yy, xx], c.idx[yy, xx] = "gorse_bloom", int(ch)
                    filled[yy, xx] = True
    c.clear(~filled)
    return c, None


# Pine resin drip (#3267): amber-gold resin weeping down rough pine bark; Dynamic Trees' exile_core:pine_resin_tap
# pod slices the 3x6 amber streak at UV [6, 5, 9, 11] onto thick pine trunks.
RESIN_TEAR = [
    ".2.",
    "321",
    "321",
    "221",
    "210",
    ".1.",
]


def pine_resin_drip(seed=3267):
    """Rough pine bark with an amber bead of fresh pine resin weeping down the centre (UV [6, 5, 9, 11])."""
    c = Canvas("oak", 2)
    c.set(ALL, streaks(seed, 0, [1, 2, 3], [3, 5, 2], run=(3, 7)))
    for dy, row in enumerate(RESIN_TEAR):
        for dx, ch in enumerate(row):
            if ch != ".":
                c.mat[5 + dy, 6 + dx] = "peach_gum"
                c.idx[5 + dy, 6 + dx] = int(ch)
    return c, None


def reindeer_lichen(seed=3270):
    """Pale grey-green tufted reindeer lichen mat (#3270, Cladonia rangiferina): tight coral-like cushions lit
    top-left over deep shadowy hollows, tiling seamlessly as a ground-cover carpet."""
    c = Canvas("reindeer_lichen", 2)
    c.set(ALL, clumps(seed, [1, 2, 3, 4], [2, 4, 5, 3], grain=1))
    # Tiny branched coral-like tufts rising from the mat, lit on top-left and shaded below-right
    r = rng(seed + 1)
    for _ in range(18):
        x, y = int(r.integers(N)), int(r.integers(N))
        c.idx[y, x] = 5
        c.idx[y, (x + 1) % N] = 4
        c.idx[(y + 1) % N, x] = 4
        c.idx[(y + 1) % N, (x + 1) % N] = 1
        c.idx[(y - 1) % N, (x + 1) % N] = 3
    # Deep moss/peat pores between cushions
    for _ in range(9):
        x, y = int(r.integers(N)), int(r.integers(N))
        c.idx[y, x] = 0
    return c, None


def cork_oak_bark(seed=3269):
    """Deeply fissured grey-brown cork oak bark (#3269): thick vertical spongy plates separated by dark craggy
    fissures with lit top-left ridges, reading clearly as cork bark on a Dynamic Trees trunk."""
    c = Canvas("cork_bark", 3)
    c.set(ALL, streaks(seed, 0, [2, 3, 4, 5], [2, 5, 5, 2], run=(3, 7)))
    # Vertical craggy fissures every few columns, slightly staggered, with a pale spongy lip on the left edge
    r = rng(seed + 1)
    for col in (1, 5, 9, 13):
        x = col
        for y in range(N):
            if r.random() < 0.25:
                x = (x + int(r.choice([-1, 1]))) % N
            c.idx[y, x] = int(r.choice([0, 1]))
            c.idx[y, (x - 1) % N] = min(5, max(c.idx[y, (x - 1) % N], 4))
            if r.random() < 0.45:
                c.idx[y, (x + 1) % N] = 1
    # Horizontal cork lenticel cracks across plates
    for _ in range(8):
        x, y = int(r.integers(N)), int(r.integers(N))
        c.idx[y, x] = 1
        c.idx[y, (x + 1) % N] = 2
    return c, None


def stripped_cork_oak_bark(seed=32690):
    """Freshly stripped cork oak inner bark (#3269): smooth warm terracotta-cinnamon cambium with fine vertical
    fibres, immediately distinguishable from the pale fissured outer cork."""
    c = Canvas("stripped_cork", 3)
    c.set(ALL, streaks(seed, 0, [2, 3, 4], [3, 6, 3], run=(4, 9)))
    soft = clumps(seed + 1, [-1, 0, 1], [2, 6, 2], grain=1)
    c.idx = np.clip(c.idx + soft, 1, 5)
    r = rng(seed + 2)
    for _ in range(10):
        x, y = int(r.integers(N)), int(r.integers(N))
        c.idx[y, x] = 1
        c.idx[(y + 1) % N, x] = 2
    return c, None


def opalised_bone(seed=3272):
    """Sun-bleached fluted bone pillar of Titan's Rest (#3272): weathered ivory flutes over deep dark-potch fissures
    holding iridescent black-opal seams."""
    r = rng(seed)
    c = Canvas("tallow", 3)
    c.set(ALL, streaks(seed, 0, [2, 3, 4, 5], [1, 4, 5, 2], run=(2, 7)))
    fiss = np.zeros((N, N), bool)
    for x in (2, 6, 10, 14):
        for y in range(N):
            fiss[y, x % N] = True
            if y in (4, 8, 12) and r.random() < 0.5:
                x += int(r.choice((-1, 1)))
                fiss[y, x % N] = True
    c.set(fiss, clumps(seed + 1, [0, 1], [3, 2]), "deepslate")
    vein = fiss & (clumps(seed + 2, [0, 1], [3, 1], grain=2) == 1)
    c.set(vein, clumps(seed + 3, [1, 2, 3], [2, 3, 2]), "opal")
    c.set(vein & ~np.roll(vein, 1, 0), 4, "opal")
    c.shift(np.roll(fiss, 1, 1) & ~fiss, 1, 2, 5)
    c.shift(np.roll(fiss, -1, 1) & ~fiss, -1, 1)
    cross = path([(0, 6), (5, 6), (6, 7), (15, 7)])
    c.set(cross, 0, "tallow")
    c.shift(np.roll(cross, -1, 0) & ~cross & (c.mat == "tallow"), 1, 2, 5)
    return c, None


def opalised_bone_top(seed=3273):
    """Cross-section of an opalised giant bone (#3272): ivory cortical rings surrounding a dark potch marrow core
    lit with iridescent opal glints."""
    from pixel_style import rings
    c = Canvas("tallow", 3)
    d = rings(7.5, 7.5, p=3)
    outer = (d >= 3.2) & (d <= 6.8)
    rim = (d > 6.8)
    marrow = (d < 3.2)
    c.set(ALL, clumps(seed, [2, 3, 4], [2, 4, 2]))
    c.set(rim, clumps(seed + 1, [0, 1, 2], [2, 4, 2]))
    k = np.floor(d * 2.0).astype(int)
    c.set(outer & (k % 2 == 0), 4)
    c.set(outer & (k % 2 == 1), 2)
    c.set(outer & (clumps(seed + 2, [0, 1], [5, 1]) == 1), 5)
    c.set(marrow, clumps(seed + 3, [0, 1, 2], [3, 3, 1]), "deepslate")
    seam = marrow & (clumps(seed + 4, [0, 1], [2, 2], grain=1) == 1)
    c.set(seam, clumps(seed + 5, [1, 2, 3], [2, 3, 2]), "opal")
    c.idx[6, 7] = 4
    c.mat[6, 7] = "opal"
    c.idx[8, 9] = 4
    c.mat[8, 9] = "opal"
    return c, None


DESIGNS = {f.__name__: f for f in (peat, gorse, pine_resin_drip, reindeer_lichen, cork_oak_bark,
                                   stripped_cork_oak_bark, opalised_bone, opalised_bone_top)}
