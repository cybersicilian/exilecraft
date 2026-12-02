"""The Fogwood's designs (Exile Wilderness, #1709), drawn with pixel_style by vanilla's rules.

Sulphur shelf: a bracket fungus on the deadfall. Its block is three stepped shelves (models/block/sulphur_shelf.json)
whose faces crop these textures: the top is orange in wavering growth zones that pale to a sulphur rim at the bottom
rows (each shelf's top face takes its uv from the bottom rows, so every shelf shows its rim at its outer edge); the
under texture's top rows are a shelf's edge (orange lip over yellow) and the rest is the pale pore surface. The item
is the cluster seen face on, three fans in tiers, rimmed in the ramp's dark.

Ramp (families.json): sulphur_shelf 6 shades, 0 the dark rim to 5 the pale sulphur margin.
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, clumps, rng


def sulphur_shelf_top(seed=1709):
    """Growth zones: rows of orange that waver by a pixel, a lighter line between zones, the sulphur margin below."""
    c = Canvas("sulphur_shelf", 2)
    y, x = np.mgrid[0:N, 0:N]
    wobble = np.round(np.sin(x * 0.9 + rng(seed).random() * 6) * 0.8).astype(int)
    zone = (y + wobble) // 3
    c.set(np.ones((N, N), bool), np.where(zone % 2 == 0, clumps(seed, [2, 3], [4, 1]), clumps(seed + 1, [2, 3], [1, 3])))
    c.set(((y + wobble) % 6 == 5) & (y < 11) & (clumps(seed + 2, [0, 1], [1, 3]) == 1), 1)  # a darker growth line
    c.set(y >= 12, 4)
    c.set(y >= 14, 5)
    c.set((y == 15) & (x % 5 == 2), 4)  # the margin is not quite even
    return c, None


def sulphur_shelf_under(seed=1710):
    """Rows 0-2 a shelf's edge (orange lip, yellow flesh); below, the pore surface: pale clumps pricked with pores."""
    c = Canvas("sulphur_shelf", 4)
    y, x = np.mgrid[0:N, 0:N]
    c.set(y >= 3, clumps(seed, [4, 5], [3, 2]))
    pores = (y >= 4) & ((x * 3 + y * 5) % 7 == 0)
    c.set(pores, 3)
    c.set(y == 0, 3)
    c.set((y == 0) & (x % 4 == 1), 2)
    c.set(y == 2, 4)
    return c, None


# The item's fans, back to front: centre x, flat base row, half-width, height.
FANS = ((5.5, 7, 5.5, 6), (10.5, 10, 5.5, 6), (7.5, 15, 7.5, 6))


def sulphur_shelf(seed=1711):
    """The item: three fans in tiers, each lapping over the one above, each orange at its base and paling to a sulphur margin,
    lit from the top left; each is rimmed in the ramp's darkest shade where it meets air or the fan behind."""
    c = Canvas("sulphur_shelf", 0)
    y, x = np.mgrid[0:N, 0:N] + 0.5
    filled = np.zeros((N, N), bool)
    for cx, base, a, b in FANS:
        r = np.hypot((x - cx) / a, (base + 0.5 - y) / b)
        fan = (r <= 1) & (y <= base + 0.5)
        shade = np.select([r > 0.78, r > 0.55, r > 0.3], [5, 4, 3], 2) - (x > cx + a * 0.45)
        shade = np.where(y > base - 0.5, 1, shade)  # the underside's shadow
        rim = fan & ~(np.roll(fan, 1, 0) & np.roll(fan, -1, 0) & np.roll(fan, 1, 1) & np.roll(fan, -1, 1))
        c.set(fan, shade)
        c.set(rim, 0)
        filled |= fan
    c.clear(~filled)
    return c, None


DESIGNS = {f.__name__: f for f in (sulphur_shelf_top, sulphur_shelf_under, sulphur_shelf)}
