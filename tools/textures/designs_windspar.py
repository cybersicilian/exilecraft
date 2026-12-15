"""The windspar's block and item art (Exile Wilderness, the Welkin's rigging wood, #3393, #3426).

The windspar is a stunted conifer on the summits above the cloud sea, flagged by the wind (docs/sky-life.md). Its
art is drawn by the fruit woods' rules (designs_fruitwoods.py: vanilla's layouts, the wood marked by its traits),
with these traits of its own:

- Bark: silver-grey and wind-scoured. Long smooth ridges whose fissures twist a little as they climb (the spiral
  grain of trees that grow in a steady wind), pale scour marks on the ridges' windward faces, no plates.
- Log end: tight rings round an off-centre pith, the wide side being the compression wood on the leeward side, and
  a drying check from the rim.
- Timber: pale straw, fine and close-grained (slow growth at altitude).
- Door: a ship's door, as the wood goes to rigging and hulls: a round brass-rimmed porthole over ledged boards.
  Trapdoor: a ship's grating, slats crossing over square openings.
- Needles: greyscale (WildClient tints them blue-grey), every spray streaming to the right, leeward, so a crown of
  them reads as flagged.

Ramps: windspar_bark, windspar_wood and windspar_wood_tone in families.json (7 shades: 0-1 fissures and joints, 2
shadow, 3-5 faces, 6 highlight). Entity sheets (boat, sign) recolour spruce's UV layout, as the redwood's do.
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, clumps, rng
from designs_fruitwood_doors import DOORS, frame, paint
from designs_fruitwoods import End, Wood, designs_for, ridges


def bark_windspar(m: str, seed: int) -> Canvas:
    """Smooth ridges whose fissures sway a pixel or two as they climb (twisted grain); scour on the lit faces."""
    c = ridges(m, seed, [5, 6, 5], None, 1, relief=1)
    sway = np.round(1.4 * np.sin(2 * np.pi * np.arange(N) / N)).astype(int)  # whole period: the bark still tiles
    c.idx = np.stack([np.roll(c.idx[y], sway[y]) for y in range(N)])
    r = rng(seed + 3)
    for _ in range(5):  # wind scour: short pale streaks just right of a fissure, where the ridge faces the weather
        y = int(r.integers(0, N))
        row = c.idx[y]
        lit = [x for x in range(N) if row[(x - 1) % N] <= 1 and row[x] >= 4]
        if lit:
            x = int(r.choice(lit))
            for dy in range(int(r.integers(2, 4))):
                if c.idx[(y + dy) % N, x] >= 4:
                    c.idx[(y + dy) % N, x] = 6
    return c


# ---------------------------------------------------------------- the ship's door and the grating hatch

PORT = {(x, y) for x in range(N) for y in range(32) if (x - 7.5) ** 2 + (y - 7.5) ** 2 <= 9.5}
RIM = {(x, y) for x in range(N) for y in range(32) if 9.5 < (x - 7.5) ** 2 + (y - 7.5) ** 2 <= 15.5} - PORT


def _door(x: int, y: int) -> str:
    f = frame(x, y, 32, hinges=(3, 4, 27, 28), knob=(18, 19), rails=(14, 23))
    if f:
        return f
    if (x, y) in PORT:
        return "."
    if (x, y) in RIM:
        return "i"
    return "abcd"[(x - 2) // 3] if x < 14 else "d"


def _trap(x: int, y: int) -> str:
    f = frame(x, y, 16)
    if f:
        return f
    gx, gy = (x - 2) % 3, (y - 2) % 3
    if gx < 2 and gy < 2:  # the grating's square openings between the slats
        return "."
    return "G" if gy == 2 else "H"


DOORS["windspar"] = (paint(32, _door), paint(16, _trap), "")


# ---------------------------------------------------------------- needles

SPRAY = ["..2233", "1234455", "..1122"]  # a twig streaming to the right, needles brightest at its lit tip


def windspar_leaves(seed: int = 3426) -> tuple[Canvas, None]:
    """Greyscale for the tint: flat sprays on a jittered grid, each streaming leeward, the rest open."""
    c = Canvas("leaves", 2)
    c.set(np.ones((N, N), bool), clumps(seed, [1, 2, 3], [2, 3, 1]))
    filled = clumps(seed + 1, [0, 1], [7, 3], grain=1) == 1
    r = rng(seed + 2)
    for gy in range(0, N, 4):
        for gx in range(0, N, 8):
            ox, oy = int(r.integers(0, 4)), int(r.integers(0, 2))
            for dy, row in enumerate(SPRAY):
                for dx, ch in enumerate(row):
                    if ch != ".":
                        y, x = (gy + oy + dy) % N, (gx + ox + dx) % N
                        c.idx[y, x] = min(5, int(ch))
                        filled[y, x] = True
    c.clear(~filled)
    return c, None


WINDSPAR = Wood("windspar", 3426, bark_windspar, "fine",
                End(rings=(1, 0, 1, 0, 1, 0, 1), centre=(6.5, 8.0), roundness=0.5, check=True), (3, 11, 7, 14))

DESIGNS = {**designs_for(WINDSPAR), "windspar_leaves": windspar_leaves}
