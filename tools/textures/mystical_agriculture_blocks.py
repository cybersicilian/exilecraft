"""Mystical Agriculture blocks, our own designs drawn with pixel_style (see mystical_agriculture.py for the build).

Storage blocks: compacted grist pressed into cakes, laid in running bond, each cake with the press's dimple.
Star grit block: crystalline grit packed into facets. Infusion altar: obsidian ashlar under a polished steel band,
a white-gold inlay frame, and on top a hand-drawn seed-and-stars sigil. Machines show how they work: polished
steel plating, a harvester whose reel turns behind a window, a growth accelerator with a white-gold lamp behind a
grille. All tile; light from the top-left; joints and grooves in the darkest shades.
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, bevel, cells, clumps, courses, path, per_unit, stamp
from sprite_kit import speckle

Design = tuple[Canvas, np.ndarray | None]
FULL = np.ones((N, N), bool)

# ---------------------------------------------------------------- storage

CAKES = [(8, [8, 8], 0), (8, [8, 8], 4)]
DIMPLES = [(3, 3), (11, 3), (7, 11), (15, 11)]


def pressed_cakes(base: str, grain: str, seed: int, share: float = 0.09,
                  grain_shades: tuple[int, int] = (2, 4)) -> Design:
    """Compacted grist: cakes in running bond, granular faces, a pressed dimple in each, grains of `grain`."""
    label, joint = courses(CAKES)
    c = Canvas(base, 1)
    c.set(~joint, clumps(seed, [3, 4, 5], [2, 5, 2], grain=1))
    per_unit(c, label, seed + 1, (-1, 0, 0, 1))
    bevel(c, label, top=+1, left=+1, bottom=-1, lo=1, hi=6)
    c.set(joint, clumps(seed + 2, [0, 1], [3, 4]))
    speckle(c, ~joint & (c.idx >= 2), grain, seed + 3, share, grain_shades)
    for x, y in DIMPLES:  # the press's pin left a pit: dark, with its lower-right lip catching the light
        x %= N
        c.mat[y, x], c.idx[y, x] = base, 2
        c.mat[y + 1, (x + 1) % N], c.idx[y + 1, (x + 1) % N] = base, 5
    return c, None


def star_grit_block(seed: int = 211) -> Design:
    """Packed star grit: crystal facets lit by face, a few with certus's pale blue cast, fine dark seams."""
    label, seams = cells(seed, 11)
    c = Canvas("white_gold", 2)
    c.set(~seams, clumps(seed, [3, 4, 5], [2, 4, 2], grain=1))
    per_unit(c, label, seed + 1, (-1, 0, 1, 1))
    bevel(c, label, top=+2, left=+1, bottom=-1, lo=2, hi=6)
    r = np.random.default_rng(seed + 2)
    for u in r.choice(np.unique(label[label > 0]), 3, replace=False):
        c.mat[label == u] = "certus"
    c.set(seams, 2)
    c.mat[seams] = "white_gold"
    for x, y in ((2, 3), (11, 6), (6, 12)):
        c.idx[y, x] = 6
    return c, None


# ---------------------------------------------------------------- steel and obsidian parts

def steel_frame(c: Canvas, width: int, mat: str = "steel"):
    """A polished steel border `width` px wide: lit top and left, shaded bottom and right, mitred corners."""
    y, x = np.mgrid[0:N, 0:N]
    top, left = y < width, x < width
    bottom, right = y >= N - width, x >= N - width
    c.mat[top | left | bottom | right] = mat
    c.idx[top | left | bottom | right] = 4
    c.idx[left & ~top & ~bottom] = 5
    c.idx[right & ~top & ~bottom] = 3
    c.idx[bottom & (x > N - 1 - y)] = 2
    c.idx[top & (x < N - 1 - y)] = 5
    c.idx[(y == 0)] = 6
    c.idx[(x == 0) & (y < N - 1)] = np.maximum(c.idx[(x == 0) & (y < N - 1)], 5)
    c.idx[y == N - 1] = 1
    c.idx[(x == N - 1) & (y > 0)] = 2
    inner = (y == width - 1) & (x >= width - 1) & (x <= N - width) | (x == width - 1) & (y >= width - 1) & (y <= N - width)
    c.idx[inner & (c.mat == mat)] = 2  # the frame's inner edge steps down into the panel


def rivet(c: Canvas, x: int, y: int, mat: str = "steel"):
    c.mat[y, x], c.idx[y, x] = mat, 6
    c.mat[y + 1, x + 1], c.idx[y + 1, x + 1] = mat, 1
    c.mat[y, x + 1], c.idx[y, x + 1] = mat, 3


def obsidian_face(seed: int) -> Canvas:
    c = Canvas("obsidian", 2)
    c.set(FULL, clumps(seed, [1, 2, 3, 4], [2, 4, 3, 1], grain=1))
    return c


# ---------------------------------------------------------------- infusion altar

SIGIL = [  # the seed-and-stars mark, drawn by hand: '#' white-gold inlay, '+' star points, 's' the seed's core
    "................",
    "................",
    "................",
    "...+.......+....",
    "..+#+..##.+#+...",
    "...+..#..#.+....",
    "......#ss#......",
    ".....#.ss.#.....",
    ".....#.ss.#.....",
    "......#ss#......",
    "...+..#..#.+....",
    "..+#+..##.+#+...",
    "...+.......+....",
    "................",
    "................",
    "................",
]


def altar_top(seed: int = 221) -> Design:
    """Obsidian slab in a polished steel frame, the sigil inlaid in white-gold with a sunk shadow."""
    c = obsidian_face(seed)
    m = stamp(SIGIL)
    inlay = m["#"] | m["+"]
    c.set(np.roll(np.roll(inlay, 1, 0), 1, 1) & ~inlay, 0)
    c.set(inlay, np.where(np.roll(inlay, 1, 0), 4, 5), "white_gold")
    c.set(m["+"], 3, "white_gold")
    c.set(m["s"], np.where(np.roll(m["s"], 1, 1), 2, 3), "white_gold")
    steel_frame(c, 2)
    return c, None


def altar_side(seed: int = 222) -> Design:
    """Top half (MA's model takes the altar's small parts from it): steel plate, an obsidian band with a
    white-gold inlay line, steel again. Bottom half (the base): a polished steel band over obsidian ashlar, a
    white-gold inlay line across it with a small lozenge at the centre."""
    c = obsidian_face(seed)
    y, x = np.mgrid[0:N, 0:N]
    steel = (y <= 2) | (y >= 6) & (y <= 9)
    c.set(steel, clumps(seed + 1, [3, 4, 5], [1, 8, 1], grain=2), "steel")
    c.set((y == 0) | (y == 6) | (y == 8), 6)
    c.set((y == 2) | (y == 7) | (y == 9), 2)
    c.set(y == 4, 4, "white_gold")
    c.set((y == 3) | (y == 5), np.where(y == 3, 1, 3), "obsidian")
    joints = (y >= 10) & ((x == 3) | (x == 11))
    c.set(joints, 0)
    c.set(np.roll(joints, 1, 1), 4)
    inlay = (y == 12) & ~joints
    lozenge = (np.abs(x - 7.5) + np.abs(y - 12) <= 2.5) & (y >= 10)
    c.set(lozenge, 1, "obsidian")
    c.set(inlay | (np.abs(x - 7.5) + np.abs(y - 12) == 1.5), 4, "white_gold")
    c.set((np.abs(x - 7.5) + np.abs(y - 12) == 1.5) & (y > 12), 2, "white_gold")
    c.set(np.roll(inlay, 1, 0) & ~lozenge, 0, "obsidian")
    c.set(y == 15, 0)
    return c, None


def altar_bottom(seed: int = 223) -> Design:
    c = obsidian_face(seed)
    steel_frame(c, 1)
    return c, None


# ---------------------------------------------------------------- machines

def machine_side(seed: int = 231) -> Design:
    """Polished steel plating: two plates with lit and shaded edges, a rivet in each corner."""
    label, joint = courses([(8, [16], 0), (8, [16], 0)])
    c = Canvas("steel", 1)
    c.set(~joint, clumps(seed, [3, 4, 5], [1, 8, 1], grain=2))
    bevel(c, label, top=+2, left=+1, bottom=-1, right=-1, lo=1, hi=6)
    c.set(joint, 1)
    for x, y in ((1, 1), (13, 1), (1, 9), (13, 9)):
        rivet(c, x, y)
    return c, None


def machine_frame(seed: int = 232) -> Design:
    """A steel frame cube: riveted beams round an obsidian panel crossed by one steel brace."""
    c = obsidian_face(seed)
    c.shift(FULL, -1, 0)
    brace = path([(3, 12), (12, 3)])
    c.set(brace, 5, "steel")
    c.set(path([(4, 12), (12, 4)]), 2, "steel")
    c.set(path([(3, 13), (13, 3)]) & ~brace, 0, "obsidian")
    steel_frame(c, 3)
    for x, y in ((0, 0), (13, 0), (0, 13), (13, 13)):
        rivet(c, x + 1, y + 1)
    return c, None


def reel(angle: float) -> np.ndarray:
    """Four reel blades from the hub at (7.5, 7.5), turned by `angle` degrees."""
    m = np.zeros((N, N), bool)
    for k in range(4):
        a = np.radians(angle + 90 * k)
        m |= path([(round(7.5 + 1.2 * np.cos(a)), round(7.5 + 1.2 * np.sin(a))),
                   (round(7.5 + 3.6 * np.cos(a)), round(7.5 + 3.6 * np.sin(a)))])
    return m


def harvester_front(angle: float = 22.5, lamp: bool = False, seed: int = 241) -> Design:
    """Steel plating with a window onto the harvesting reel; a lamp under it lights when running."""
    c, _ = machine_side(seed)
    y, x = np.mgrid[0:N, 0:N]
    win = (x >= 3) & (x <= 12) & (y >= 3) & (y <= 12)
    c.set(win, clumps(seed + 1, [1, 2], [3, 1], grain=2), "obsidian")
    c.set(win & ((x == 3) | (y == 3)), 0, "obsidian")
    c.set(win & (x + y >= 8) & (x + y <= 9) & (y <= 6), 4, "obsidian")
    blades = reel(angle) & win
    c.set(blades, 4, "steel")
    c.set(np.roll(blades, 1, 0) & win & ~blades, 2, "steel")
    hub = (x >= 7) & (x <= 8) & (y >= 7) & (y <= 8)
    c.set(hub, np.where((x == 7) & (y == 7), 6, 3), "steel")
    rim = ((x == 2) | (x == 13)) & (y >= 2) & (y <= 13) | ((y == 2) | (y == 13)) & (x >= 2) & (x <= 13)
    c.set(rim, np.where((x == 2) | (y == 2), 5, 2), "steel")
    glow = None
    if lamp:
        glow = (y == 14) & (x >= 7) & (x <= 8)
        c.set(glow, np.where(x == 7, 6, 5), "white_gold")
    else:
        c.set((y == 14) & (x >= 7) & (x <= 8), 1, "obsidian")
    return c, glow


def growth_accelerator(seed: int = 251) -> Design:
    """Obsidian in a steel frame; at its heart a white-gold lamp seen through a two-bar grille."""
    c = obsidian_face(seed)
    y, x = np.mgrid[0:N, 0:N]
    d = np.abs(x - 7.5) + np.abs(y - 7.5)
    lamp = d <= 4.5
    c.set(d <= 5.5, 0)
    c.set(lamp, np.clip(np.round(6 - d * 0.75), 3, 6).astype(int), "white_gold")
    bars = ((y == 5) | (y == 10)) & (x >= 3) & (x <= 12)
    c.set(bars, np.where(x < 8, 5, 3), "steel")
    c.set(np.roll(bars, 1, 0) & lamp & ~bars, 2, "white_gold")
    steel_frame(c, 2)
    return c, lamp & ~bars
