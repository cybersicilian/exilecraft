"""Designs for the ring biomes' own blocks (Exile Wilderness, docs/biomes.md "Thirteen of our own"), drawn with
pixel_style by vanilla's rules and merged into build_families.py's table.

Blackmoss Fen: peat, the fen's slow fuel (#1708): dark rust-brown bog laid down in thin layers, with pale straw
fibres of old moss and sedge caught in it and a few wet pores.

Material names refer to ramps in families.json: peat has 7 shades (0-1 pores, 2 shadow, 3-5 faces, 6 a lit lip),
peat_fibre 4 (0 its shadow side, 3 its lit end).
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, clumps, rng, streaks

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


DESIGNS = {f.__name__: f for f in (peat,)}
