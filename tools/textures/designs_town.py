"""Town-building designs (Exile Command and the settlement blocks), drawn with pixel_style by vanilla's rules.

The Command Post is a campaign table: an oak top framed in mitred boards with a pinned map under it (sea washed
darker along the west coast, an inked shoreline, a river, a compass cross and two marker pins, copper for ours and
brass for a townsperson's post), plank aprons, square legs shod in brass, and a brass pointer rod.

Material names refer to ramps in families.json ("oak" is palette.json's wood ramp, 7 shades: 0-1 joints, 2 shadow,
3-5 faces, 6 highlight; "parchment" 7, "ink" 3, "brass" 7, "copper" 7).
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, bevel, clumps, courses, path, per_unit, stamp, streaks

ALL = np.ones((N, N), bool)

# The table top: 'T', 'L', 'B', 'R' the frame's boards (mitred at the corners), '~' sea, 'c' shore ink, 'r' river,
# 'k' compass ink, 'p' copper pin, 'b' brass pin, '.' dry land.
MAP_TABLE = [
    "TTTTTTTTTTTTTTTT",
    "LTTTTTTTTTTTTTTR",
    "LL~~~c........RR",
    "LL~~c......r..RR",
    "LL~c.......r..RR",
    "LL~c......r...RR",
    "LL~~c.....r.p.RR",
    "LL~~~c...r....RR",
    "LL~~~~c..r....RR",
    "LL~~~c..r.....RR",
    "LL~~c..r....k.RR",
    "LL~c..b.r..kkkRR",
    "LL~c.....r..k.RR",
    "LL~~c....r....RR",
    "LBBBBBBBBBBBBBBR",
    "BBBBBBBBBBBBBBBB",
]


def command_post_top(seed=201):
    """The map table's top face: a 2 px mitred oak frame lit from the top-left around a 12x12 parchment map."""
    m = stamp(MAP_TABLE)
    c = Canvas("oak", 4)
    label = np.zeros((N, N), int)
    for uid, ch in enumerate("TLBR", 1):
        label[m[ch]] = uid
    wood = label > 0
    c.set(m["T"] | m["B"], streaks(seed, 1, [3, 4, 5], [2, 5, 2], run=(2, 6)))
    c.set(m["L"] | m["R"], streaks(seed + 1, 0, [3, 4, 5], [2, 5, 2], run=(2, 6)))
    bevel(c, label, top=+1, left=+1, bottom=-1, right=-1, lo=2, hi=6, wrap=False)
    c.shift(m["B"] | m["R"], -1, 2, 6)  # the far boards sit in shadow
    c.set(~wood, clumps(seed + 2, [4, 5, 6], [2, 6, 3], grain=1), "parchment")
    c.set(m["~"], clumps(seed + 3, [2, 3], [3, 5], grain=1), "parchment")
    c.set(m["c"], 1, "ink")
    c.set(m["r"], 2, "parchment")
    c.set(m["k"], 0, "ink")
    for ch, mat in (("p", "copper"), ("b", "brass")):
        c.set(m[ch], 5, mat)
        y, x = np.argwhere(m[ch])[0]
        c.set(_at(y + 1, x + 1), 2, "parchment")  # the pin's shadow on the paper
    return c, None


def _at(y: int, x: int) -> np.ndarray:
    m = np.zeros((N, N), bool)
    m[y % N, x % N] = True
    return m


def command_post_apron(seed=202):
    """Oak boards 4 px high (the model's apron samples rows 2-4, one board's lit top, face and shadow)."""
    label, joint = courses([(4, [16], 3), (4, [16], 11), (4, [16], 6), (4, [16], 14)])
    label, joint = np.roll(label, 2, 0), np.roll(joint, 2, 0)
    c = Canvas("oak", 1)
    c.set(~joint, streaks(seed, 1, [3, 4, 5], [3, 5, 2], run=(2, 7)))
    per_unit(c, label, seed + 1, choices=(-1, 0, 1))
    bevel(c, label, top=+1, left=+1, bottom=-1, lo=2, hi=6)
    c.set(joint, 1)
    c.set(path([(6, 3), (7, 3)]), 2)  # a nail pair on the apron
    return c, None


def command_post_leg(seed=203):
    """Square oak legs 2 px wide with vertical grain, lit on the left, and a brass shoe on the last two rows."""
    c = Canvas("oak", 4)
    c.set(ALL, streaks(seed, 0, [3, 4, 5], [2, 5, 2], run=(3, 7)))
    x = np.arange(N)[None, :].repeat(N, 0)
    c.shift(x % 2 == 0, +1, 2, 6)
    c.shift(x % 2 == 1, -1, 2, 6)
    shoe = np.zeros((N, N), bool)
    shoe[14:, :] = True
    c.set(shoe & (x % 2 == 0), 5, "brass")
    c.set(shoe & (x % 2 == 1), 3, "brass")
    c.idx[14, ::2] = 6
    c.idx[5, :] = np.where(x[5] % 2 == 0, 5, 4)  # end grain where the leg meets the apron
    c.idx[:2, :] = np.where(x[:2] % 2 == 0, 5, 3)  # the leg's foot (its down face samples rows 0-1)
    return c, None


def command_post_brass(seed=204):
    """Polished brass in 2 px rods: each rod's top row and left column bright, a soft clump along its length."""
    c = Canvas("brass", 4)
    c.set(ALL, clumps(seed, [3, 4, 5], [2, 6, 2], grain=1))
    y = np.arange(N)[:, None].repeat(N, 1)
    c.shift(y % 2 == 0, +1, 2, 6)
    c.shift(y % 2 == 1, -1, 1, 6)
    c.idx[:, 0] = np.maximum(c.idx[:, 0], 5)
    c.idx[0, :6] = 6
    c.idx[1, 1] = 3
    return c, None


DESIGNS = {f.__name__: f for f in (command_post_top, command_post_apron, command_post_leg, command_post_brass)}
