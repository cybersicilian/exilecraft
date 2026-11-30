"""Mystical Agriculture crop art, our own designs: the shared growth stages and the fruiting heads.

The plant: a jointed stalk in muted green-grey with long arching blades, side stalks from stage 2, white-gold
nodes from stage 4 and a sheathed bud at stage 6. Stage 7 is the bare mature plant; its head is a separate
overlay (MA's `flower` texture) drawn per material kind: ingot-shaped pods for metals, a faceted bud for gems, a
dusty puff for dusts, knobbly nodules for stone, a flame-shaped bloom for fiery things. Heads are in shade digits
of one ramp: MA's templates (flower_ingot etc.) use the neutral ramp and are tinted by MA; per-crop heads use the
crop's ramp. Cross-model textures, 16x16, transparent background (cutout).
"""
from __future__ import annotations

import numpy as np

from pixel_style import Canvas

Design = tuple[Canvas, np.ndarray | None]

STAGES = [  # hand-drawn growth: digits are stem shades, b-d white-gold nodes, light from the left
    ["................"] * 12 + [
        "................",
        "......6.........",
        ".......5..6.....",
        ".......5..5.....",
    ],
    ["................"] * 10 + [
        "................",
        "........6.......",
        ".....6..5.......",
        "......4.5..6....",
        ".......45.4.....",
        "........54......",
    ],
    ["................"] * 8 + [
        "........6.......",
        "........5.......",
        "....6...53......",
        ".....4..53...6..",
        "......4.53..4...",
        "..6....453.4....",
        "...44...5334....",
        ".....4..53......",
    ],
    ["................"] * 6 + [
        "........6.......",
        "........53......",
        "........53......",
        "...6....53......",
        "....4...53...6..",
        "....5...53..5...",
        ".6...4..53.4..6.",
        "..44..4.5334.44.",
        "....4..4532.4...",
        ".......453......",
    ],
    ["................"] * 5 + [
        "........6.......",
        "........53......",
        "........53......",
        "..5.....53......",
        "..53....cd...5..",
        "...5....53..53..",
        "...53...53..5...",
        "6...5...53.53..6",
        ".44.53..cd.5.44.",
        "...4.5.453.54...",
        "....4.4.5335....",
    ],
    ["................"] * 4 + [
        "........6.......",
        "........53......",
        "........53......",
        "..6.....cd......",
        "..5.....53...6..",
        "..53....53...5..",
        "...5....cd..53..",
        "...53...53..5...",
        "6...cd..53.dc..6",
        ".44.53..cd.5.44.",
        "...4.5.453.54...",
        "....4.4.5335....",
    ],
    ["................"] * 2 + [
        ".......d........",
        ".......5d.......",
        "......553.......",
        "......553.......",
        ".......53.......",
        "..6.....cd......",
        "..5.....53...6..",
        "..53....53...5..",
        "...5....cd..53..",
        "...53...53..5...",
        "6...cd..53.dc..6",
        ".44.53..cd.5.44.",
        "...4.5.453.54...",
        "....4.4.5335....",
    ],
    ["................"] * 6 + [
        "........53......",
        "........53......",
        "........cd......",
        "...5....53...5..",
        "...53...53..53..",
        "6...5...cd..5..6",
        ".44.53..53.53.4.",
        "...44cd.cd.dc4..",
        "....4.5453.54...",
        ".....4.45335....",
    ],
]
NODE = {"b": 1, "c": 1, "d": 2}


def crop_stage(stage: int) -> Design:
    c = Canvas("stem", 0)
    c.alpha[:] = 0
    for y, row in enumerate(STAGES[stage]):
        for x, ch in enumerate(row):
            if ch.isdigit():
                c.mat[y, x], c.idx[y, x], c.alpha[y, x] = "stem", int(ch), 255
            elif ch in NODE:
                c.mat[y, x], c.idx[y, x], c.alpha[y, x] = "white_gold", NODE[ch] + (stage >= 6), 255
    return c, None


HEADS: dict[str, list[str]] = {
    "ingot": [
        "................",
        "................",
        "......5665......",
        "......4432......",
        "...5665..5665...",
        "...4432..4432...",
        ".......32.......",
        ".566.......566..",
        ".4432......4432.",
        "................",
    ],
    "gem": [
        "................",
        "......56........",
        ".....5665.......",
        "....566544......",
        "....5654432.....",
        ".....44332......",
        "......321.......",
        "..5.........5...",
        ".564.......564..",
        "..3.........3...",
    ],
    "dust": [
        "......5.6.......",
        "....6.56665.....",
        "...556665.4.....",
        "....6555544.....",
        "...56544433.5...",
        "....4443332.....",
        ".....43.32......",
        ".5.6.......6.5..",
        "..55.......54...",
        "...3........3...",
    ],
    "rock": [
        "................",
        "................",
        ".....5665.......",
        "....566544.5....",
        "...56554433.....",
        "....5443332.....",
        "......221.......",
        ".56........56...",
        "5543......5543..",
        ".32........32...",
    ],
    "flame": [
        "........5.......",
        ".......56.......",
        "......5654......",
        ".....566543.....",
        ".....5654432....",
        "......54332.....",
        ".......321......",
        "..5.........5...",
        ".564.......564..",
        "..3.........3...",
    ],
    "face": [
        "................",
        ".....5666.......",
        "....566655......",
        "...56166514.....",
        "...45555443.....",
        "....444332......",
        ".....3321.......",
        "..5.........5...",
        ".564.......564..",
        "..3.........3...",
    ],
}
KIND_HEAD = {"ingot": "ingot", "rod": "ingot", "gem": "gem", "diamond": "gem", "tall_gem": "gem",
             "quartz": "gem", "dust": "dust", "rock": "rock", "flame": "flame", "face": "face"}


def head(kind: str, mat: str) -> Design:
    """The fruiting head (MA's stage-7 `flower` overlay) of a material kind, in `mat`'s ramp."""
    c = Canvas(mat, 0)
    c.alpha[:] = 0
    for y, row in enumerate(HEADS[KIND_HEAD[kind]]):
        for x, ch in enumerate("." + row[:-1]):  # drawn centred on x 7.5; the stalk stands at 8-9
            if ch.isdigit():
                c.idx[y, x], c.alpha[y, x] = int(ch), 255
    return c, None
