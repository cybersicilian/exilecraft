"""The pack's own block designs, drawn with pixel_style by vanilla's rules (not recolours of vanilla textures).

Each design returns (Canvas, glow mask or None). Material names refer to ramps in families.json. Stone and wood
ramps have 7 shades: 0-1 joints and grooves, 2 shadow rows, 3-5 faces, 6 highlights.

The Sunken Foundry's two stones are designs_foundry.py's (the bell foundry, fitted from drafts); the masonry,
polished slab and embers here are shared with it and designs_wild.py. Redwood: deep vertical bark fissures broken by
cross-checks, thick bark rims on log ends, long-grain boards, framed door panes.
"""
from __future__ import annotations

import numpy as np

from pixel_style import (N, Canvas, bevel, clumps, courses, path, per_unit, rings, rng, stamp, streaks)

# ---------------------------------------------------------------- shared masonry


def masonry(mat: str, rows, seed: int, faces=(3, 4, 5), weights=(2, 6, 2)) -> tuple[Canvas, np.ndarray, np.ndarray]:
    label, joint = courses(rows)
    c = Canvas(mat, 1)
    c.set(~joint, clumps(seed, list(faces), list(weights)))
    per_unit(c, label, seed + 7)
    bevel(c, label, lo=2, hi=6)
    c.set(joint, clumps(seed + 3, [0, 1], [2, 5]))
    return c, label, joint


def slab_frame(c: Canvas):
    """A whole-block slab's lit border, as on vanilla polished stones."""
    c.idx[0, :] = 6
    c.idx[:, 0] = np.maximum(c.idx[:, 0], 5)
    c.idx[N - 1, :] = 2
    c.idx[1:, N - 1] = 3


def polished(mat: str, seed: int) -> Canvas:
    c = Canvas(mat, 4)
    c.set(np.ones((N, N), bool), clumps(seed, [3, 4, 5], [1, 6, 2], grain=2))
    slab_frame(c)
    return c


# ---------------------------------------------------------------- embers (glow is the ember material)

def embers(c: Canvas, where: np.ndarray, seed: int, share: float = 0.25) -> np.ndarray:
    """Turn part of `where` into ember (runs, not dots), and warm the stone right above each ember pixel."""
    f = clumps(seed, [0, 1], [1 - share, share], grain=2)
    glow = where & (f == 1)
    heat = clumps(seed + 5, [1, 2, 3, 4], [2, 3, 3, 1])
    c.set(glow, heat, "ember")
    above = np.roll(glow, -1, 0) & ~glow & (c.mat == "forge")
    c.shift(above, 1, 2, 6)
    return glow


# ---------------------------------------------------------------- redwood

def bark(seed: int) -> Canvas:
    """Deep vertical fissures that wander a pixel now and then, ridges lit on their left, cross-checks."""
    r = rng(seed)
    c = Canvas("bark", 3)
    c.set(np.ones((N, N), bool), streaks(seed, 0, [2, 3, 4, 5], [1, 4, 4, 1], run=(2, 5)))
    starts = [0, 3, 5, 8, 11, 13]
    fiss = np.zeros((N, N), bool)
    for i, x in enumerate(starts):
        for y in range(N):
            fiss[y, x % N] = True
            if y in (4, 11) and r.random() < 0.6:
                x += int(r.choice((-1, 1)))
                fiss[y, x % N] = True
    c.set(fiss, clumps(seed + 1, [0, 1], [2, 1]))
    left = np.roll(fiss, 1, 1) & ~fiss
    right = np.roll(fiss, -1, 1) & ~fiss
    c.shift(left, 1, 2, 6)
    c.shift(right, -1, 1)
    for x, y in [(1, 6), (9, 2), (6, 13), (14, 9)]:
        c.set(path([(x, y), (x + 1, y)]) & ~fiss, 1)
    return c


def redwood_log(seed=51):
    return bark(seed), None


def log_end(mat: str, seed: int, rim_mat: str | None, rim: float) -> Canvas:
    """A sawn end: square-ish growth rings, one lit and one dark in turn, a darker core and pith, and a rim (bark,
    or the cut edge of a stripped log)."""
    d = rings(7.5, 7.5, p=8)
    k = np.floor(d).astype(int)
    c = Canvas(mat, 3)
    c.set(np.ones((N, N), bool), np.where(k % 2 == 0, 5, 3))
    c.shift(d < 2.5, -1, 1)
    c.set(d < 0.8, 1)
    c.shift(clumps(seed, [0, 1], [7, 1]) == 1, -1, 1)
    outer = d >= rim
    if rim_mat:
        c.set(outer, clumps(seed + 1, [2, 3, 4], [2, 4, 2]), rim_mat)
        c.set(outer & (clumps(seed + 2, [0, 1], [6, 1], grain=0) == 1), 1)
    else:
        c.set(outer, 2)
    return c


def redwood_log_top(seed=52):
    return log_end("wood", seed, "bark", 6.5), None


def stripped_side(mat: str, seed: int, levels=(3, 4, 5), weights=(2, 5, 2)) -> Canvas:
    c = Canvas(mat, 4)
    c.set(np.ones((N, N), bool), streaks(seed, 0, list(levels), list(weights), run=(3, 8)))
    r = rng(seed + 3)
    for x0 in (2, 7, 12):
        x = x0
        for y in range(N):
            c.idx[y, x % N] = 2
            if r.random() < 0.15:
                x += int(r.choice((-1, 1)))
    return c


def stripped_redwood_log(seed=53):
    return stripped_side("wood", seed), None


def stripped_redwood_log_top(seed=52):
    return log_end("wood", seed, None, 7.2), None


def redwood_heartwood(seed=54):
    return stripped_side("heart", seed, (2, 3, 4, 5), (2, 4, 3, 1)), None


def redwood_heartwood_top(seed=55):
    c = log_end("heart", seed, None, 7.2)
    c.shift(np.ones((N, N), bool), 0, 1, 5)
    return c, None


def redwood_planks(seed=56):
    rows = [(4, [16], 12), (4, [16], 5), (4, [16], 15), (4, [16], 8)]
    label, joint = courses(rows)
    c = Canvas("wood", 1)
    c.set(~joint, streaks(seed, 1, [3, 4, 5], [3, 5, 2], run=(2, 7)))
    per_unit(c, label, seed + 1, choices=(-1, 0, 1))
    bevel(c, label, top=+1, left=+1, bottom=-1, lo=2, hi=6)
    c.set(joint, 1)
    c.set(path([(3, 9), (4, 9)]), 2)
    c.idx[10, 3] = 5
    return c, None


def framed(art: list[str], seed: int, wrap: bool) -> Canvas:
    """Joinery from ASCII art: each letter is one piece of wood (grain along its long side), '.' is open (glass
    pane, transparent), 'h' and 'k' are iron (hinge, handle)."""
    masks = stamp(art)
    c = Canvas("wood", 4)
    label = np.zeros((N, N), int)
    for i, (ch, m) in enumerate(sorted(masks.items())):
        if ch in "hk":
            continue
        ys, xs = np.nonzero(m)
        axis = 0 if np.ptp(ys) > np.ptp(xs) else 1
        c.set(m, streaks(seed + i, axis, [3, 4, 5], [2, 5, 2], run=(2, 6)))
        label[m] = i + 1
    bevel(c, label, top=+1, left=+1, bottom=-2, right=-1, lo=1, hi=6, wrap=wrap)
    open_ = np.array([[ch == "." for ch in row] for row in art])
    c.clear(open_)
    for ch, shades in (("h", [1, 3]), ("k", [2, 4])):
        if ch in masks:
            m = masks[ch]
            c.set(m, np.where(np.roll(m, 1, 0), shades[0], shades[1]), "iron")
    return c


DOOR_TOP = [
    "TTTTTTTTTTTTTTTT",
    "TTTTTTTTTTTTTTTT",
    "hL.....MM.....RR",
    "hL.....MM.....RR",
    "LL.....MM.....RR",
    "LL.....MM.....RR",
    "LLmmmmmMMnnnnnRR",
    "LL.....MM.....RR",
    "LL.....MM.....RR",
    "LL.....MM.....RR",
    "LL.....MM.....RR",
    "BBBBBBBBBBBBBBBB",
    "BBBBBBBBBBBBBBBB",
    "LLppppppppppppRR",
    "LLppppppppppppRR",
    "LLppppppppppppRR",
]
DOOR_BOTTOM = [
    "LLppppppppppppRR",
    "LLppppppppppppRR",
    "LLppppppppppkkRR",
    "LLppppppppppkkRR",
    "LLppppppppppppRR",
    "LLppppppppppppRR",
    "CCCCCCCCCCCCCCCC",
    "CCCCCCCCCCCCCCCC",
    "hLqqqqqqqqqqqqRR",
    "hLqqqqqqqqqqqqRR",
    "LLqqqqqqqqqqqqRR",
    "LLqqqqqqqqqqqqRR",
    "LLqqqqqqqqqqqqRR",
    "LLqqqqqqqqqqqqRR",
    "DDDDDDDDDDDDDDDD",
    "DDDDDDDDDDDDDDDD",
]
TRAPDOOR = [
    "TTTTTTTTTTTTTTTT",
    "TTTTTTTTTTTTTTTT",
    "LL.....MM.....RR",
    "LL.....MM.....RR",
    "LL.....MM.....RR",
    "LL.....MM.....RR",
    "LL.....MM.....RR",
    "LLmmmmmMMnnnnnRR",
    "LLmmmmmMMnnnnnRR",
    "LL.....MM.....RR",
    "LL.....MM.....RR",
    "LL.....MM.....RR",
    "LL.....MM.....RR",
    "LL.....MM.....RR",
    "BBBBBBBBBBBBBBBB",
    "BBBBBBBBBBBBBBBB",
]


def redwood_door_top(seed=57):
    return framed(DOOR_TOP, seed, wrap=False), None


def redwood_door_bottom(seed=58):
    return framed(DOOR_BOTTOM, seed, wrap=False), None


def redwood_trapdoor(seed=59):
    return framed(TRAPDOOR, seed, wrap=True), None


SPRIG = ["3.3.", "2442", ".1.1"]  # a flat redwood spray: needles off a lit twig


def redwood_leaves(seed=60):
    """Greyscale for the biome tint: sprays on a jittered grid, the rest open, as vanilla leaves are built."""
    c = Canvas("leaves", 2)
    c.set(np.ones((N, N), bool), clumps(seed, [1, 2, 3], [2, 3, 1]))
    filled = clumps(seed + 1, [0, 1], [6, 4], grain=1) == 1
    r = rng(seed + 2)
    for gy in range(0, N, 4):
        for gx in range(0, N, 4):
            ox, oy = int(r.integers(0, 4)), int(r.integers(0, 2))
            for dy, row in enumerate(SPRIG):
                for dx, ch in enumerate(row):
                    if ch != ".":
                        y, x = (gy + oy + dy) % N, (gx + ox + dx) % N
                        c.idx[y, x] = int(ch) + 1
                        filled[y, x] = True
    c.clear(~filled)
    return c, None


SAPLING = [
    "................",
    ".......4........",
    "......243.......",
    "......3442......",
    ".....23t432.....",
    "......2t4.......",
    "....2334t43.....",
    ".....23t442.....",
    "...23443t4432...",
    "....223t4322....",
    "..2344433t4432..",
    "...22333t3322...",
    "........t.......",
    "........T.......",
    "........t.......",
    "................",
]


def redwood_sapling(seed=61):
    m = stamp(SAPLING)
    c = Canvas("needle", 0)
    for ch in "1234":
        if ch in m:
            c.set(m[ch], int(ch) - 1)
    c.set(m["t"], 4, "bark")
    c.set(m["T"], 2, "bark")
    c.clear(~np.any([m[k] for k in m], axis=0))
    return c, None


# ---------------------------------------------------------------- kilns and the blast furnace hearth

BRICK = [(4, [8, 8], 0), (4, [8, 8], 4), (4, [8, 8], 0), (4, [8, 8], 4)]  # vanilla bricks' layout


def brick_face(seed: int) -> Canvas:
    c, _, joint = masonry("brick", BRICK, seed)
    c.set(joint, clumps(seed + 3, [0, 1, 2], [2, 4, 2]), "mortar")
    return c


HATCH = [
    "................",
    "................",
    "..ssssssssssss..",
    "..sDDDDDDDDDDs..",
    "..hhhDDDDDDDDs..",
    "..sDDDDDDDDDDs..",
    "..sDDggggggDDs..",
    "..sDDDDDDDDDDs..",
    "..sDDggggggDks..",
    "..sDDDDDDDDDks..",
    "..sDDggggggDDs..",
    "..sDDDDDDDDDDs..",
    "..hhhDDDDDDDDs..",
    "..sDDDDDDDDDDs..",
    "..ssssssssssss..",
    "................",
]


def hatch(seed: int, lit: bool):
    """An iron-hinged door set in brick: a plate with three draught slits, a latch, a dark seam round it. Lit, the
    slits and the seam's lower half glow."""
    c, m = brick_face(seed), stamp(HATCH)
    door = m["D"]
    c.set(door, clumps(seed + 5, [2, 3], [3, 2]), "iron")
    c.idx[3, 3:13] = 4
    c.idx[3:14, 3] = np.maximum(c.idx[3:14, 3], 3)
    c.idx[13, 4:13] = 1
    c.set(m["s"], 0, "iron")
    c.set(m["g"], 0, "iron")
    for ch, shades in (("h", [1, 3]), ("k", [2, 4])):
        c.set(m[ch], np.where(np.roll(m[ch], 1, 0), shades[0], shades[1]), "iron")
    if not lit:
        return c, None
    lower = np.zeros_like(door)
    lower[9:, :] = True
    glow = m["g"] | (m["s"] & lower)
    c.set(glow, clumps(seed + 9, [2, 3, 4], [2, 3, 2]), "ember")
    return c, glow


def kiln_hatch_front(seed=71):
    return hatch(seed, False)


def kiln_hatch_front_lit(seed=71):
    return hatch(seed, True)


HEARTH = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    ".....LLLLLL.....",
    "....LLLLLLLL....",
    "....LooooooL....",
    "....LooooooL....",
    "....LooooooL....",
    "....LooooooL....",
    "....LooooooL....",
    "....LooooooL....",
    "...pppppppppp...",
    "................",
]
HEAT = {1: ([0, 1], [3, 2]), 2: ([1, 2, 3], [2, 3, 2]), 3: ([3, 4, 5], [2, 3, 3])}


def hearth(seed: int, stage: int):
    """The hearth's tap arch: a fireclay surround, the throat, an iron lip below. The throat glows dull red, orange,
    then white with the heat stage; at white the joints nearest the arch glow too."""
    c, m = brick_face(seed), stamp(HEARTH)
    c.set(m["L"], clumps(seed + 4, [3, 4, 5], [2, 4, 2]), "mortar")
    c.idx[6, 5:11] = 6
    throat = m["o"]
    c.set(throat, clumps(seed + 6, [0, 1], [3, 2]), "forge")
    c.idx[8, 5:11] = 0
    c.set(m["p"], 3, "iron")
    c.idx[14, 3:13] = np.where(np.arange(3, 13) % 3 == 0, 4, 3)
    if stage == 0:
        return c, None
    hot = throat.copy()
    hot[8, :] = stage == 3
    levels, weights = HEAT[stage]
    c.set(hot, clumps(seed + 8 + stage, levels, weights), "ember")
    glow = hot
    if stage == 3:
        below = np.zeros_like(throat)
        below[9:, :] = True
        near = (c.mat == "mortar") & (c.idx <= 2) & below & (rings(7.5, 11.0, 2.0) < 7.5)
        c.set(near, clumps(seed + 12, [1, 2], [2, 1]), "ember")
        glow = glow | near
    return c, glow


def blast_furnace_front(seed=81):
    return hearth(seed, 0)


def blast_furnace_front_1(seed=81):
    return hearth(seed, 1)


def blast_furnace_front_2(seed=81):
    return hearth(seed, 2)


def blast_furnace_front_3(seed=81):
    return hearth(seed, 3)

DESIGNS = {f.__name__: f for f in (
    redwood_log, redwood_log_top, stripped_redwood_log, stripped_redwood_log_top, redwood_heartwood,
    redwood_heartwood_top, redwood_planks, redwood_door_top, redwood_door_bottom, redwood_trapdoor, redwood_leaves,
    redwood_sapling, kiln_hatch_front, kiln_hatch_front_lit, blast_furnace_front, blast_furnace_front_1,
    blast_furnace_front_2, blast_furnace_front_3)}
