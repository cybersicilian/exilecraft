#!/usr/bin/env python3
"""The Chemist's lab (#1120, #1189): the bench and its four appliances, drawn by pixel_style's rules on palette.json's
ramps, with their block models, blockstates and item models. Our own designs, not recolours.

Materials follow docs/progression/chemistry-early.md: wood, fired clay and stone at Act 0; kiln glass and a copper
still-head for the retort at Act 1; fireclay and bone ash for the cupel hearth at Act 2.

- chemists_bench: a framed oak worktop with a slate panel (a dried ring where a flask stood, a potash splash), on
  four square legs with a low shelf; a stone mortar and pestle and a corked flask on top, a covered jar and a crock of
  white crystals on the shelf.
- leaching_tub: a coopered tub of staves bound with two withy hoops, brimming with tea-brown lye (froth at the
  staves, a tide line above it) and a wooden tap low on its front: soak and drain.
- roasting_hearth: a low red-brick hearth in lime mortar with a kerb, an ash-pit mouth in front, a raked ash bed and
  a fired-clay roasting dish in the middle.
- retort: a glass retort on a little clay brazier, capped with a copper still-head whose beak runs down into a glass
  receiver. Glass is translucent, so the charge (#1156) shows in the bulb.
- cupel_hearth: a pale fireclay firepot on a firebrick base, a clay tuyere through its front, a bed of charcoal and a
  bone-ash cupel at its heart.

Room for #1156 and #1161 (workshop/client/ApplianceRenderer): the working charge turns at the block's centre about
8.8 px up, and finished products bob over the top centre. So each appliance keeps its centre open there: the tub's
lye is at 8 px, the dish and cupel are flat and centred, the retort's bulb is glass, and nothing stands above the
centre. Appliances face the player who places them (ApplianceBlock.FACING); models are drawn facing north.

    python3 tools/textures/chemists_lab.py                 # write textures, models, blockstates, item models
    python3 tools/textures/chemists_lab.py --check         # exit 1 if any output is stale
    python3 tools/textures/chemists_lab.py --sheet out.png # also a review sheet: views of each model + textures
"""
from __future__ import annotations

import argparse
import io
import json
import sys
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from chemists_lab_models import BLOCKS, blockstate, models  # noqa: E402
from core_blocks import boards, grain_boards, rows  # noqa: E402
from pixel_style import N, Canvas, bevel, cells, clumps, courses, per_unit, rings, streaks  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
RAMPS: dict[str, list[str]] = json.loads((Path(__file__).parent / "palette.json").read_text())["ramps"]
YY, XX = np.mgrid[0:N, 0:N]
ALL = np.ones((N, N), bool)
Mask = np.ndarray


def noise(c: Canvas, where: Mask, mat: str, levels: list[int], weights: list[float], seed: int, grain: float = 1.0):
    c.set(where, clumps(seed, levels, weights, grain), mat)


def dot(c: Canvas, x: int, y: int, shade: int, mat: str | None = None, alpha: int | None = None) -> None:
    c.idx[y, x] = shade
    if mat:
        c.mat[y, x] = mat
    if alpha is not None:
        c.alpha[y, x] = alpha


def ring(x0: int, y0: int, x1: int, y1: int) -> Mask:
    """The 1 px border of the rectangle [x0, x1) x [y0, y1)."""
    return rows(y0, y1, x0, x1) & ~rows(y0 + 1, y1 - 1, x0 + 1, x1 - 1)


def bricks(c: Canvas, mat: str, seed: int, faces: list[int], mortar: tuple[str, int], height: int = 4) -> None:
    """Running-bond bricks, 8 px long, `height` px courses, lit top-left; the mortar its own material and shade."""
    label, joint = courses([(height, [8, 8], (i % 2) * 4) for i in range(N // height)])
    noise(c, ALL, mat, faces, [2, 5, 2], seed)
    per_unit(c, label, seed + 1)
    bevel(c, label, top=+1, left=0, bottom=-1, right=0, lo=1, hi=len(RAMPS[mat]) - 1)
    c.set(joint, mortar[1], mortar[0])


# ---------------------------------------------------------------- the bench

def bench_top() -> Canvas:
    """Up face of the worktop: an oak frame mitred at the corners round a slate panel set a step down."""
    c = Canvas("wood", 4)
    dv, dh = np.minimum(YY, 15 - YY), np.minimum(XX, 15 - XX)
    frame = (dv < 2) | (dh < 2)
    horiz, vert = frame & (dv < dh), frame & (dh < dv)
    c.set(horiz, streaks(1101, 1, [3, 4, 5], [2, 4, 2]), "wood")
    c.set(vert, streaks(1102, 0, [3, 4, 5], [2, 4, 2]), "wood")
    c.set(frame & (dv == dh), 1, "wood")                       # the mitres
    c.shift(rows(0, 1) & horiz, +1, 1, 6)
    c.shift(rows(0, 16, 0, 1) & vert, +1, 1, 6)
    c.shift(rows(15, 16) & horiz, -1, 1)
    c.shift(rows(0, 16, 15, 16) & vert, -1, 1)
    panel = rows(2, 14, 2, 14)
    noise(c, panel, "stone", [1, 2, 3], [2, 5, 2], 1103)
    c.set(rows(2, 3, 2, 14) | rows(2, 14, 2, 3), 0, "stone")   # the frame's shadow on the slate
    c.shift(rows(13, 14, 3, 14) | rows(3, 14, 13, 14), +1, 0, 4)
    r = rings(10.5, 5.5, p=2)
    stain = (r >= 1.6) & (r < 2.5) & panel & (clumps(1104, [0, 1], [1, 2]) == 1)
    c.set(stain, 3, "ash")                                     # where a flask of lime water stood
    for x, y, s in ((4, 10, 4), (5, 10, 3), (5, 11, 4), (6, 11, 3), (4, 12, 3)):
        dot(c, x, y, s, "ash")                                 # a splash of potash
    return c


def bench_wood() -> Canvas:
    """Atlas. Rows 0-2: the worktop's edge (lit lip, face, shadow); row 1 is also the shelf's edge. Rows 3-15:
    upright planks 4 px wide; the legs sample cols 0-1 (lit left column) of rows 3-13."""
    c = Canvas("wood", 3)
    label = np.where(XX % 4 == 3, 0, XX // 4 + 1)
    c.set(ALL, streaks(1201, 0, [2, 3, 4], [2, 5, 2], run=(2, 5)), "wood")
    per_unit(c, label, 1202)
    c.shift((XX % 4 == 0) & (YY >= 3), +1, 1, 5)
    c.set((label == 0) & (YY >= 3), 1, "wood")
    edge = streaks(1203, 1, [-1, 0, 0, 1], [1, 2, 2, 1])
    c.set(rows(0, 1), np.clip(5 + edge, 4, 6))
    c.set(rows(1, 2), np.clip(4 + edge, 3, 5))
    c.set(rows(2, 3), np.clip(2 + edge, 1, 2))
    return c


def bench_boards() -> Canvas:
    """The worktop's underside and the shelf: long boards with staggered end joints."""
    c = Canvas("wood", 3)
    label, joint = boards([4, 4, 4, 4], [[11], [4], [13], [7]])
    grain_boards(c, label, joint, 1301, levels=(2, 3, 4))
    return c


def bench_ware() -> Canvas:
    """Atlas of the things on the bench, each region named by the face that samples it:
    mortar sides cols 0-3 rows 0-1, top cols 0-3 rows 2-5; pestle sides col 4 rows 0-2, top col 4 row 3;
    flask sides cols 6-9 rows 0-2, top cols 6-9 rows 3-6; neck sides cols 10-11 rows 0-1, cork cols 10-11 rows 2-3;
    jar sides cols 0-3 rows 8-11, its linen cover cols 4-7 rows 8-11; crock sides cols 0-3 rows 12-14, top cols 4-7
    rows 12-15. The rest is stone so the texture reads as one material wherever it is sampled."""
    c = Canvas("stone", 3)
    noise(c, ALL, "stone", [2, 3, 4], [2, 5, 2], 1401)
    # mortar: a lipped stone bowl with ground powder in it
    c.set(rows(0, 1, 0, 4), 5, "stone")
    noise(c, rows(1, 2, 0, 4), "stone", [3, 4], [2, 1], 1402)
    c.set(rows(2, 6, 0, 4), 4, "stone")
    c.set(rows(2, 3, 0, 4) | rows(2, 6, 0, 1), 5, "stone")
    for x, y, s, m in ((1, 3, 1, "stone"), (2, 3, 1, "stone"), (1, 4, 4, "ash"), (2, 4, 3, "ash")):
        dot(c, x, y, s, m)
    # pestle
    for y, s in ((0, 4), (1, 4), (2, 3), (3, 5)):
        dot(c, 4, y, s, "stone")
    # flask: pale glass over a finger of lye
    c.set(rows(0, 1, 6, 10), 4, "glass")
    c.set(rows(1, 2, 6, 10), 3, "lye")
    c.set(rows(2, 3, 6, 10), 2, "lye")
    dot(c, 6, 1, 5, "glass")
    dot(c, 9, 1, 2, "glass")
    dot(c, 9, 2, 1, "glass")
    c.set(rows(3, 7, 6, 10), 3, "glass")
    c.set(rows(3, 4, 6, 10) | rows(3, 7, 6, 7), 4, "glass")
    dot(c, 6, 3, 5, "glass")
    for x, y, s, m in ((10, 0, 4, "glass"), (11, 0, 3, "glass"), (10, 1, 3, "glass"), (11, 1, 2, "glass"),
                       (10, 2, 5, "wood"), (11, 2, 4, "wood"), (10, 3, 4, "wood"), (11, 3, 3, "wood")):
        dot(c, x, y, s, m)
    # jar: fired clay under a linen cover tied with twine
    noise(c, rows(10, 12, 0, 4), "fired_clay", [2, 3], [1, 2], 1403)
    c.set(rows(8, 9, 0, 4), 4, "linen")
    c.set(rows(9, 10, 0, 4), 2, "rope")
    c.set(rows(10, 12, 0, 1), 4, "fired_clay")
    c.set(rows(11, 12, 1, 4), 2, "fired_clay")
    noise(c, rows(8, 12, 4, 8), "linen", [3, 4], [1, 2], 1404)
    c.set(rows(8, 9, 4, 8) | rows(8, 12, 4, 5), 5, "linen")
    dot(c, 6, 10, 2, "rope")
    # crock: open, with white crystals of potash
    c.set(rows(12, 13, 0, 4), 5, "fired_clay")
    noise(c, rows(13, 15, 0, 4), "fired_clay", [2, 3], [1, 2], 1405)
    c.set(rows(13, 15, 0, 1), 4, "fired_clay")
    c.set(ring(4, 12, 8, 16), 4, "fired_clay")
    c.set(rows(12, 13, 4, 8) | rows(12, 16, 4, 5), 5, "fired_clay")
    for x, y, s in ((5, 13, 5), (6, 13, 3), (5, 14, 4), (6, 14, 5)):
        dot(c, x, y, s, "salt")
    return c


# ---------------------------------------------------------------- the leaching tub

def tub_staves(seed: int, levels: list[int], joint: int) -> Canvas:
    c = Canvas("wood", levels[1])
    label = np.where(XX % 4 == 3, 0, XX // 4 + 1)
    c.set(ALL, streaks(seed, 0, levels, [2, 5, 2], run=(2, 5)), "wood")
    per_unit(c, label, seed + 1)
    c.shift(XX % 4 == 0, +1, 1, 5)
    c.set(label == 0, joint, "wood")
    return c


def tub_side() -> Canvas:
    """Outside (rows 6-15 show, the wall's top at row 6): staves 4 px wide bound by two withy hoops."""
    c = tub_staves(2101, [2, 3, 4], 1)
    c.shift(rows(6, 7), +1, 1, 6)
    for y in (8, 13):
        c.set(rows(y, y + 1), np.where((XX + y) % 3 == 0, 3, 4), "rope")
        c.set(rows(y + 1, y + 2), np.where((XX + y) % 3 == 0, 1, 2), "rope")
        c.shift(rows(y + 2, y + 3) & (c.mat == "wood"), -1, 1)
    return c


def tub_inner() -> Canvas:
    """Inside of the staves (rows 6-7 show above the lye, row 7 a crust where the lye has dried). Rows 0-1 cols
    0-1: the tap's mouth; cols 2-3: its sides."""
    c = tub_staves(2201, [1, 2, 3], 0)
    c.shift(rows(6, 7), +1, 1, 5)
    c.set(rows(7, 8) & (clumps(2202, [0, 1], [3, 2]) == 1), 2, "salt")
    for x, y, s in ((0, 0, 5), (1, 0, 4), (0, 1, 4), (1, 1, 0)):
        dot(c, x, y, s, "wood")
    c.set(rows(0, 1, 2, 4), 4, "wood")
    c.set(rows(1, 2, 2, 4), 2, "wood")
    return c


def tub_top() -> Canvas:
    """Rim (the 1 px ring at 1 and 14): stave ends with dark joints. Inside: the tub's bottom boards, seen from below."""
    c = Canvas("wood", 3)
    label, joint = boards([4, 4, 4, 4], [[6], [12], [2], [9]])
    grain_boards(c, label, joint, 2301, levels=(2, 3, 4))
    rim = ring(1, 1, 15, 15)
    noise(c, rim, "wood", [4, 5], [2, 1], 2302)
    c.set(rim & (((XX % 4 == 3) & ((YY == 1) | (YY == 14))) | ((YY % 4 == 3) & ((XX == 1) | (XX == 14)))), 1, "wood")
    return c


def tub_liquor() -> Canvas:
    """The lye (cols and rows 2-13 show): still, tea-brown, froth against the staves, a glint at top-left."""
    c = Canvas("lye", 3)
    noise(c, ALL, "lye", [2, 3, 4], [2, 4, 2], 2401, grain=2)
    edge = ring(2, 2, 14, 14)
    c.set(edge & (clumps(2402, [0, 1], [1, 1]) == 1), 5, "lye")
    c.set(edge & (c.idx != 5), 4, "lye")
    for x, y in ((4, 4), (5, 4), (4, 5), (11, 9)):
        dot(c, x, y, 5)
    for x, y in ((10, 4), (5, 11)):                             # bubbles
        dot(c, x, y, 5)
        dot(c, x + 1, y + 1, 2)
    return c


# ---------------------------------------------------------------- the roasting hearth

def hearth_side() -> Canvas:
    """Red brick in lime mortar (the hearth makes the quicklime). Rows 8-9 are the kerb, sooted; 10-15 the base."""
    c = Canvas("fired_clay", 3)
    bricks(c, "fired_clay", 3101, [2, 3, 3], ("ash", 4))
    c.shift(rows(8, 10) & (c.mat == "fired_clay") & (clumps(3102, [0, 1], [1, 1]) == 1), -1, 1)
    return c


def hearth_front() -> Canvas:
    """The side's bricks with an ash-pit mouth (cols 5-10, rows 12-15) under a lintel of upright headers."""
    c = hearth_side()
    lintel = rows(11, 12, 4, 12)
    c.set(lintel, np.where(XX % 2 == 0, 4, 3), "fired_clay")
    c.set(rows(10, 11, 4, 12), 4, "ash")
    mouth = rows(12, 16, 5, 11)
    noise(c, mouth, "ink", [0, 1], [3, 1], 3201)
    c.set(rows(12, 13, 5, 11), 0, "ink")
    noise(c, rows(15, 16, 5, 11), "ash", [1, 2], [1, 1], 3202)
    return c


def hearth_top() -> Canvas:
    """The 2 px kerb (brick tops, mortared every 4 px) round a raked ash bed with lumps of charcoal."""
    c = Canvas("ash", 3)
    noise(c, ALL, "ash", [2, 3, 4], [2, 5, 2], 3301)
    c.shift((YY % 3 == 0), -1, 1)                               # the rake's furrows
    lumps = clumps(3302, [0, 1], [7, 1]) == 1
    c.set(lumps, 1, "ink")
    c.set(np.roll(np.roll(lumps, -1, 0), -1, 1) & ~lumps, 2, "ash")
    kerb = (np.minimum(YY, 15 - YY) < 2) | (np.minimum(XX, 15 - XX) < 2)
    noise(c, kerb, "fired_clay", [2, 3, 3], [1, 2, 1], 3303)
    along = np.where(np.minimum(YY, 15 - YY) < 2, XX, YY)
    c.set(kerb & (along % 4 == 3), 4, "ash")
    c.shift(kerb & ((YY == 0) | (XX == 0)), +1, 1, 4)
    c.shift(kerb & ((YY == 15) | (XX == 15)), -1, 1)
    return c


def hearth_dish() -> Canvas:
    """Atlas. Cols and rows 4-11: the fired-clay roasting dish from above (a lit rim, a scorched floor kept plain at
    the centre where the charge lies). Row 1 cols 4-11: the dish's edge. The rest fired clay."""
    c = Canvas("fired_clay", 3)
    noise(c, ALL, "fired_clay", [2, 3, 4], [2, 5, 2], 3401)
    c.set(rows(1, 2, 4, 12), np.where(XX % 3 == 0, 4, 5), "fired_clay")
    rim = ring(4, 4, 12, 12)
    c.set(rim, 4, "fired_clay")
    c.set(rim & ((YY == 4) | (XX == 4)), 5, "fired_clay")
    c.set(rim & ((YY == 11) | (XX == 11)), 3, "fired_clay")
    floor = rows(5, 11, 5, 11)
    noise(c, floor, "fired_clay", [1, 2, 2], [1, 2, 1], 3402)
    c.set(rows(5, 6, 5, 11) | rows(5, 11, 5, 6), 1, "fired_clay")
    return c


# ---------------------------------------------------------------- the retort

def retort_stand() -> Canvas:
    """A coil-built clay brazier. Rows 12-15, cols 5-10 are its sides (a draught hole at cols 7-8, rows 13-15);
    cols and rows 5-10 its top (a rim round the bulb's seat)."""
    c = Canvas("fired_clay", 3)
    noise(c, ALL, "fired_clay", [2, 3, 4], [2, 5, 2], 4101)
    c.shift(YY % 2 == 1, -1, 1)                                 # the coils
    c.set(rows(12, 13, 5, 11), 5, "fired_clay")
    c.set(rows(15, 16, 5, 11), 2, "fired_clay")
    c.set(rows(13, 16, 7, 9), 0, "ink")
    c.set(rows(13, 14, 7, 9), 3, "fired_clay")
    dot(c, 7, 15, 0, "ember")                                   # a dull coal in the draught hole (no glow)
    rim = ring(5, 5, 11, 11)
    c.set(rim, 4, "fired_clay")
    c.set(rim & ((YY == 5) | (XX == 5)), 5, "fired_clay")
    return c


GLASS_ALPHA = 90


def retort_glass() -> Canvas:
    """Translucent kiln glass. Regions: bulb sides cols 5-10 rows 6-11, bulb top cols 5-10 rows 0-5 (both with
    their corners cut away so the bulb reads round); receiver sides cols 0-3 rows 6-9, top cols 0-3 rows 10-13
    (its upper corners cut, its neck's seat dark); receiver neck sides cols 12-13 rows 6-8, mouth cols 12-13
    rows 9-10. Elsewhere plain glass."""
    c = Canvas("glass", 3)
    noise(c, ALL, "glass", [2, 3, 4], [2, 4, 2], 4201)
    c.alpha[:] = GLASS_ALPHA

    def vessel(x0: int, y0: int, x1: int, y1: int, cut_bottom: bool = True) -> None:
        edge = ring(x0, y0, x1, y1)
        c.set(edge, 2, "glass")
        c.alpha[edge] = 170
        c.set(rows(y0 + 1, y1 - 1, x0 + 1, x0 + 2), 5, "glass")   # the highlight down its left
        c.alpha[rows(y0 + 1, y1 - 2, x0 + 1, x0 + 2)] = 210
        for x, y in ((x0, y0), (x1 - 1, y0)) + (((x0, y1 - 1), (x1 - 1, y1 - 1)) if cut_bottom else ()):
            c.alpha[y, x] = 0

    vessel(5, 6, 11, 12)
    vessel(5, 0, 11, 6)
    vessel(0, 6, 4, 10, cut_bottom=False)
    vessel(0, 10, 4, 14)
    vessel(12, 6, 14, 9, cut_bottom=False)
    c.set(rows(9, 11, 12, 14), 2, "glass")
    c.alpha[rows(9, 11, 12, 14)] = 200
    dot(c, 13, 10, 0, "glass", 230)
    return c


def retort_copper() -> Canvas:
    """Hammered copper. Head sides cols 0-3 rows 0-1 (a lit lip over a seam); head top cols 0-3 rows 2-5 (a domed
    cap with a knop); beak sides cols 0-5 row 8, its end col 6 row 8."""
    c = Canvas("copper", 3)
    noise(c, ALL, "copper", [2, 3, 4], [2, 5, 2], 4301)
    c.set(rows(0, 1, 0, 4), 5, "copper")
    c.set(rows(1, 2, 0, 4), np.where(XX % 2 == 0, 3, 2), "copper")
    top = rows(2, 6, 0, 4)
    c.set(top, 4, "copper")
    c.set(ring(0, 2, 4, 6) & ((YY == 5) | (XX == 3)), 3, "copper")
    c.set(rows(2, 3, 0, 4) | rows(2, 6, 0, 1), 5, "copper")
    dot(c, 1, 3, 6)
    dot(c, 2, 4, 2)
    c.set(rows(8, 9, 0, 6), np.where(XX % 2 == 0, 5, 4), "copper")
    dot(c, 6, 8, 1)
    return c


# ---------------------------------------------------------------- the cupel hearth

def cupel_side() -> Canvas:
    """Pale firebrick in thin fireclay joints. Rows 7-9 (the firepot's wall) are glazed darker by the heat."""
    c = Canvas("raw_clay", 3)
    bricks(c, "raw_clay", 5101, [2, 3, 4], ("raw_clay", 1))
    c.shift(rows(7, 10) & (clumps(5102, [0, 1], [1, 1]) == 1), -1, 1)
    c.set(rows(7, 8) & (c.idx >= 2), 4, "raw_clay")              # the firepot's lip
    return c


def cupel_top() -> Canvas:
    """The firepot's 2 px wall (firebrick ends) round a bed of charcoal lumps."""
    c = Canvas("ink", 1)
    label, border = cells(5201, 18)
    lit = (label % 3 == 0)
    c.set(label > 0, 2, "ink")
    c.set((label > 0) & lit, 1, "ash")
    c.set((label > 0) & ~lit & (clumps(5202, [0, 1], [3, 1]) == 1), 0, "ash")
    c.set(border, 0, "ink")
    wall = ((np.minimum(YY, 15 - YY) >= 1) & (np.minimum(YY, 15 - YY) < 3) & (np.minimum(XX, 15 - XX) >= 1)) | \
           ((np.minimum(XX, 15 - XX) >= 1) & (np.minimum(XX, 15 - XX) < 3) & (np.minimum(YY, 15 - YY) >= 1))
    noise(c, wall, "raw_clay", [2, 3], [1, 2], 5203)
    along = np.where(np.minimum(YY, 15 - YY) < 3, XX, YY)
    c.set(wall & (along % 4 == 0), 1, "raw_clay")
    c.shift(wall & ((YY == 1) | (XX == 1)), +1, 1, 4)
    edge = (np.minimum(YY, 15 - YY) == 0) | (np.minimum(XX, 15 - XX) == 0)
    noise(c, edge, "raw_clay", [2, 3], [1, 1], 5204)
    return c


def cupel_cupel() -> Canvas:
    """Atlas. Cols and rows 6-9: the bone-ash cupel from above (a lit rim round its hollow); row 0 cols 6-9: its edge.
    Cols 0-1 rows 0-1: the tuyere's mouth; cols 2-3 rows 0-1: its clay sides. The rest bone ash."""
    c = Canvas("bone", 3)
    noise(c, ALL, "bone", [2, 3, 4], [2, 5, 2], 5301)
    c.set(rows(0, 1, 6, 10), 4, "bone")
    rim = ring(6, 6, 10, 10)
    c.set(rim, 4, "bone")
    c.set(rim & ((YY == 6) | (XX == 6)), 5, "bone")
    c.set(rows(7, 8, 7, 9), 2, "bone")
    c.set(rows(8, 9, 7, 9), 3, "bone")
    for x, y, s, m in ((0, 0, 4, "fired_clay"), (1, 0, 3, "fired_clay"), (0, 1, 3, "fired_clay"), (1, 1, 0, "ink")):
        dot(c, x, y, s, m)
    c.set(rows(0, 1, 2, 4), 4, "fired_clay")
    c.set(rows(1, 2, 2, 4), 2, "fired_clay")
    return c


DESIGNS: dict[str, Callable[[], Canvas]] = {
    "chemists_bench_top": bench_top, "chemists_bench_wood": bench_wood, "chemists_bench_boards": bench_boards,
    "chemists_bench_ware": bench_ware,
    "leaching_tub_side": tub_side, "leaching_tub_inner": tub_inner, "leaching_tub_top": tub_top,
    "leaching_tub_liquor": tub_liquor,
    "roasting_hearth_side": hearth_side, "roasting_hearth_front": hearth_front, "roasting_hearth_top": hearth_top,
    "roasting_hearth_dish": hearth_dish,
    "retort_stand": retort_stand, "retort_glass": retort_glass, "retort_copper": retort_copper,
    "cupel_hearth_side": cupel_side, "cupel_hearth_top": cupel_top, "cupel_hearth_cupel": cupel_cupel,
}


# ---------------------------------------------------------------- output

def png(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG")
    return buf.getvalue()


def outputs() -> dict[Path, bytes]:
    out: dict[Path, bytes] = {ASSETS / f"textures/block/{n}.png": png(fn().render(RAMPS)) for n, fn in DESIGNS.items()}
    for name, model in models().items():
        if name != "chemists_bench":
            continue  # the appliances have moving parts: working_blocks.py writes them (works_lab.py)
        out[ASSETS / f"models/block/{name}.json"] = (json.dumps(model, indent=2) + "\n").encode()
    for name, facing in BLOCKS.items():
        if facing:
            continue
        out[ASSETS / f"blockstates/{name}.json"] = (json.dumps(blockstate(name, facing), indent=2) + "\n").encode()
        out[ASSETS / f"models/item/{name}.json"] = (json.dumps({"parent": f"exile_core:block/{name}"}, indent=2) + "\n").encode()
    return out


def sheet(path: Path) -> None:
    """Four views of each model (front-left, front-right, back, from above; the front is north), then each texture
    at 8x and tiled 3x3."""
    from block_preview import view
    from sprite_kit import review_sheet, stack
    tex = {n: Image.open(ASSETS / f"textures/block/{n}.png").convert("RGBA") for n in DESIGNS}
    bg, cell = (58, 54, 50, 255), 240
    views = []
    for model in models().values():
        faces = {f"#{k}": tex[v.split("/")[-1]] for k, v in model["textures"].items()}
        row = Image.new("RGBA", (4 * cell, cell), bg)
        for i, (yaw, pitch) in enumerate(((-150, 30), (150, 30), (30, 30), (-160, 65))):
            row.alpha_composite(view(model, faces, yaw, pitch, px=9.5, size=cell, background=bg), (i * cell, 0))
        views.append(row)
    trows = [(n, [("8x", im), ("3x3", _tiled(im))]) for n, im in tex.items()]
    stack(views + [review_sheet(trows, px=128, cols=3)]).convert("RGB").save(path)


def _tiled(im: Image.Image) -> Image.Image:
    out = Image.new("RGBA", (48, 48))
    for i in range(3):
        for j in range(3):
            out.alpha_composite(im, (16 * i, 16 * j))
    return out


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--sheet", type=Path)
    args = ap.parse_args()
    files = outputs()
    stale = [p for p, b in files.items() if not p.exists() or p.read_bytes() != b]
    if args.check:
        if stale:
            sys.exit(f"{len(stale)} stale, e.g. {stale[0].relative_to(ROOT)}")
        print(f"chemist's lab: {len(files)} files up to date")
        return
    for p, b in files.items():
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_bytes(b)
    print(f"wrote {len(files)} files ({len(stale)} changed)")
    if args.sheet:
        sheet(args.sheet)
        print("sheet", args.sheet)


if __name__ == "__main__":
    main()
