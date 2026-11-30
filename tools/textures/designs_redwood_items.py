"""Redwood item sprites (#297): the door, sign, hanging sign, boat and chest boat icons as our own designs.

Item icons are free-form, so unlike the boat and sign entity textures (UV atlases that must keep vanilla's layout)
they are drawn, not recoloured: silhouettes from ASCII, each part shaded as a lit lump with sprite_kit.dome_shade and
rimmed in its own material's darkest shade. The door repeats the block's framed panes and iron hinges; the boat is a
clinker-built hull with a thwart; the chest boat carries an iron-banded chest.
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas
from sprite_kit import dome_shade, mask_of

DOOR = [
    "...DDDDDDDDDD...",
    "...DDDDDDDDDD...",
    "..hDDppDDppDD...",
    "...DDppDDppDD...",
    "...DDppDDppDD...",
    "...DDDDDDDDDD...",
    "...DDppDDppDD...",
    "...DDppDDppDD...",
    "...DDDDDDDDDD...",
    "...DDDDDDDDkD...",
    "...DDDDDDDDDD...",
    "...DDqqqqqqDD...",
    "..hDDqqqqqqDD...",
    "...DDqqqqqqDD...",
    "...DDDDDDDDDD...",
    "...DDDDDDDDDD...",
]
SIGN = [
    "................",
    "................",
    ".BBBBBBBBBBBBBB.",
    ".BBBBBBBBBBBBBB.",
    ".BBssssssssssBB.",
    ".BBBBBBBBBBBBBB.",
    ".BBsssssssBBBBB.",
    ".BBBBBBBBBBBBBB.",
    ".BBBBBBBBBBBBBB.",
    "......PP........",
    "......PP........",
    "......PP........",
    "......PP........",
    "......PP........",
    "......PP........",
    "................",
]
HANGING_SIGN = [
    "................",
    ".RRRRRRRRRRRRRR.",
    ".RRRRRRRRRRRRRR.",
    "...c........c...",
    "...c........c...",
    "..BBBBBBBBBBBB..",
    "..BBBBBBBBBBBB..",
    "..BBssssssssBB..",
    "..BBBBBBBBBBBB..",
    "..BBsssssBBBBB..",
    "..BBBBBBBBBBBB..",
    "..BBBBBBBBBBBB..",
    "................",
    "................",
    "................",
    "................",
]
BOAT = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    ".T............T.",
    ".TT....tt....TT.",
    ".HHHHHHHHHHHHHH.",
    "..HHHHHHHHHHHH..",
    "..LLLLLLLLLLLL..",
    "...HHHHHHHHHH...",
    "....LLLLLLLL....",
    "................",
    "................",
]
CHEST_BOAT = [
    "................",
    "................",
    "................",
    "................",
    "......CCCC......",
    "......CkkC......",
    "......CCCC......",
    ".T....CCCC....T.",
    ".TT...CCCC...TT.",
    ".HHHHHHHHHHHHHH.",
    "..HHHHHHHHHHHH..",
    "..LLLLLLLLLLLL..",
    "...HHHHHHHHHH...",
    "....LLLLLLLL....",
    "................",
    "................",
]


def sprite(art: list[str], parts: list[tuple[str, str, int, float]], insets: dict[str, tuple[str, int]]) -> Canvas:
    """Each (chars, material, seed, flat) part shaded as a lump; inset chars painted flat (panes, carving, chain)."""
    c = Canvas("wood", 0)
    c.alpha[:] = 0
    for chars, mat, seed, flat in parts:
        m = mask_of(art, chars)
        if m.any():
            dome_shade(c, m, mat, seed, shades=(0, 6 if mat != "iron" else 4), flat=flat)
    for ch, (mat, shade) in insets.items():
        m = mask_of(art, ch)
        c.mat[m], c.idx[m], c.alpha[m] = mat, shade, 255
    return c


def redwood_door_item(seed=301):
    c = sprite(DOOR, [("Dpq", "wood", seed, 0.6)], {"p": ("wood", 1), "h": ("iron", 2), "k": ("iron", 3)})
    q = mask_of(DOOR, "q")  # the lower panel: raised, so lit along its top-left and shaded below
    c.idx[q] = 3
    c.idx[np.roll(q, 1, 0) & ~q & mask_of(DOOR, "D")] = 2
    c.idx[11, 5:11] = 4
    return c, None


def redwood_sign_item(seed=302):
    return sprite(SIGN, [("Bs", "wood", seed, 0.7), ("P", "bark", seed + 1, 0.3)], {"s": ("wood", 2)}), None


def redwood_hanging_sign_item(seed=303):
    return sprite(HANGING_SIGN, [("R", "bark", seed, 0.3), ("Bs", "wood", seed + 1, 0.7)],
                  {"s": ("wood", 2), "c": ("iron", 2)}), None


def boat(art: list[str], seed: int) -> Canvas:
    c = sprite(art, [("HLTt", "wood", seed, 0.4), ("Ck", "wood", seed + 1, 0.5)], {"k": ("iron", 3)})
    for y in np.nonzero(mask_of(art, "L").any(1))[0]:  # clinker laps: each strake's lower edge in shadow
        row = mask_of(art, "L")[y]
        c.idx[y, row] = np.maximum(c.idx[y, row] - 2, 1)
    t = mask_of(art, "t")
    c.idx[t] = 5  # the thwart, lit
    cb = mask_of(art, "C")
    if cb.any():  # iron bands round the chest
        ys = np.nonzero(cb.any(1))[0]
        band = cb & np.isin(np.arange(N)[:, None], [ys[0], ys[-1]])
        c.mat[band], c.idx[band] = "iron", 2
    return c


def redwood_boat_item(seed=304):
    return boat(BOAT, seed), None


def redwood_chest_boat_item(seed=305):
    return boat(CHEST_BOAT, seed), None


DESIGNS = {f.__name__: f for f in (redwood_door_item, redwood_sign_item, redwood_hanging_sign_item,
                                   redwood_boat_item, redwood_chest_boat_item)}
