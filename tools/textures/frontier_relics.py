"""Exile Frontier's boss summons and drops (#250), drawn by vanilla's item rules for frontier_items.py.

Each replaces a vanilla placeholder with an original design on palette.json ramps, lit from the top-left and rimmed in
its own material's darkest shade:
- Cracked Tuning Fork (summons the Tolling Ring): an upright bellbronze fork, one tine snapped short and cracked.
- Storm Lens (calls the Gale Orrery): a round lens in a brass ring on a short brass handle, storm-grey cloud in it.
- Orrery Gimbal (the Orrery's drop): two brass rings, the inner one tilted on iron pivots, an iron hub.
- Regent's Ember (the Slag Regent's core): a slag-crusted lump split by glowing seams (heat, so ember is right).
- Cinderite Ingot: the pack's ingot drawing on its own cinder-red ramp, pitted like cooled slag.
- Kindled Crucible: the Keeper's Crucible blackened by the Nether's heat, melt brimming and running down its side.
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, path, rng
from sprite_kit import _shift, dome_shade, rims

Mask = np.ndarray
Pixel = tuple[int, int]


def blank(material: str) -> Canvas:
    c = Canvas(material, 0)
    c.alpha[:] = 0
    return c


def grow(m: Mask) -> Mask:
    """4-neighbour dilation, no wrap."""
    return m | _shift(m, 1, 0) | _shift(m, -1, 0) | _shift(m, 0, 1) | _shift(m, 0, -1)


def rim_of(m: Mask) -> Mask:
    t, l, b, r = rims(m)
    return t | l | b | r


def body(c: Canvas, m: Mask, material: str, seed: int, shades: tuple[int, int] = (0, 6), **kw) -> None:
    """A lit lump, its whole edge in the material's darkest shade (the pack's item rim)."""
    dome_shade(c, m, material, seed, shades, **kw)
    c.idx[rim_of(m)] = shades[0]


def by_angle(xx: np.ndarray, yy: np.ndarray, cx: float, cy: float, lo: int, hi: int) -> np.ndarray:
    """Shade a ring by where it faces: brightest toward the top-left light, darkest toward the bottom-right."""
    a = np.arctan2(yy - cy, xx - cx)
    t = 0.5 - 0.5 * np.cos(a - np.arctan2(-1, -1))
    return np.round(hi - t * (hi - lo)).astype(int)


GRID = np.mgrid[0:N, 0:N]


# ---------------------------------------------------------------- Cracked Tuning Fork

def cracked_tuning_fork() -> Canvas:
    c = blank("bellbronze")
    m = np.zeros((N, N), bool)
    m[1:11, 3:7] = True     # the whole tine
    m[4:11, 9:13] = True    # the snapped tine, its top broken off jagged
    m[9:12, 3:13] = True    # the yoke
    m[11:16, 6:10] = True   # the stem
    for y, x in ((11, 3), (11, 12), (4, 12), (4, 11), (5, 12)):
        m[y, x] = False
    body(c, m, "bellbronze", 2501, (0, 6), flat=0.4)
    c.idx[7, 10] = c.idx[7, 11] = c.idx[8, 11] = 1  # the crack across it
    c.idx[6, 10] = 5                                # its lit lip
    return c


# ---------------------------------------------------------------- Storm Lens

def storm_lens() -> Canvas:
    c = blank("brass")
    yy, xx = GRID
    cx, cy = 9.5, 6.5
    r = np.hypot(xx - cx, yy - cy)
    disk = r <= 5.9
    handle = grow(path([(5, 11), (2, 14)])) & ~disk
    ring = disk & (r > 4.4)
    glass = disk & ~ring
    shade = by_angle(xx, yy, cx, cy, 2, 5)
    c.mat[disk | handle], c.alpha[disk | handle] = "brass", 255
    c.idx[ring] = shade[ring]
    c.idx[ring & (r > 5.3)] = 1
    body(c, handle, "brass", 2601, (1, 5))
    # glass: lit toward the top-left, a grey storm cloud low in it, one glint
    c.mat[glass] = "glass"
    c.idx[glass] = np.clip(by_angle(xx, yy, cx, cy, 1, 4) - 0, 1, 4)[glass]
    cloud = glass & (yy >= 7) & (np.hypot(xx - 10.5, (yy - 8) * 1.6) < 3.2)
    c.mat[cloud], c.idx[cloud] = "steel", np.where(yy[cloud] == 7, 4, 3)
    for x, y in ((7, 4), (8, 3)):
        c.idx[y, x] = 5
    c.idx[rim_of(disk)] = 0
    c.mat[rim_of(disk)] = "brass"
    return c


# ---------------------------------------------------------------- Orrery Gimbal

def orrery_gimbal() -> Canvas:
    c = blank("brass")
    yy, xx = GRID
    cx = cy = 7.5
    r = np.hypot(xx - cx, yy - cy)
    outer = (r > 5.4) & (r <= 7.4)
    # the inner ring, tilted: an ellipse whose long axis runs bottom-left to top-right
    u, v = ((xx - cx) + (yy - cy)) / np.sqrt(2), ((xx - cx) - (yy - cy)) / np.sqrt(2)
    e = np.hypot(v / 4.6, u / 2.3)
    inner = (e > 0.72) & (e <= 1.12)
    pins = grow(path([(11, 4), (12, 3)]) | path([(4, 11), (3, 12)])) & ~outer
    hub = r <= 1.3
    c.mat[outer | inner], c.alpha[outer | inner] = "brass", 255
    c.idx[outer] = by_angle(xx, yy, cx, cy, 2, 6)[outer]
    c.idx[outer & (r > 6.8)] = 0
    c.idx[outer & (r <= 5.9)] = 1
    c.idx[inner] = by_angle(xx, yy, cx, cy, 1, 5)[inner]
    for m in (pins, hub):
        c.mat[m], c.alpha[m] = "iron", 255
    c.idx[pins] = 2
    c.idx[hub] = 3
    c.idx[6, 6] = c.idx[3, 11] = c.idx[11, 3] = 5
    c.idx[8, 8] = 1
    return c


# ---------------------------------------------------------------- Regent's Ember

def regents_ember() -> Canvas:
    c = blank("blackened_iron")
    yy, xx = GRID
    wob = rng(2801).normal(0, 0.35, (N, N))
    m = (np.hypot((xx - 7.6) / 6.1, (yy - 8.0) / 5.4) + 0.08 * wob) <= 1.0
    body(c, m, "blackened_iron", 2802, (1, 5))  # shade 0 is near black: rim one up, as Scorchsteel
    inside = m & ~grow(~m)
    seams = (path([(4, 6), (6, 8), (6, 10), (8, 11)]) | path([(6, 8), (9, 7), (11, 5)])
             | path([(9, 7), (10, 9), (12, 10)])) & inside
    c.mat[seams], c.idx[seams] = "ember", 2
    glow = seams & ((xx + yy) % 3 == 0)
    c.idx[glow] = 3
    c.idx[7, 9] = 4
    c.mat[7, 9] = "ember"
    return c


# ---------------------------------------------------------------- Cinderite Ingot

PITS: list[Pixel] = [(3, 7), (6, 9), (10, 10), (12, 8)]


def cinderite_ingot(ingot_canvas: Canvas) -> Canvas:
    """ingot_canvas: the pack's ingot drawing already on the cinderite ramp; cooled-slag pits on its faces."""
    for x, y in PITS:
        ingot_canvas.idx[y, x] = max(ingot_canvas.idx[y, x] - 2, 1)
    return ingot_canvas


# ---------------------------------------------------------------- Kindled Crucible

RUN: list[list[Pixel]] = [[(6, 5)], [(6, 5), (6, 6)], [(6, 5), (6, 6), (6, 7)], [(6, 5), (6, 6)], [(6, 5)]]


def kindle(frames: list[Canvas]) -> list[Canvas]:
    """The Keeper's Crucible frames, blackened and brimming: melt one shade hotter, a runnel down the front."""
    out = []
    for c, run in zip(frames, RUN):
        iron = c.mat == "iron"
        c.mat[iron] = "blackened_iron"
        c.idx[iron] = np.clip(c.idx[iron] - 1, 1, 5)  # one shade darker, rim kept off near-black as Scorchsteel
        melt = c.mat == "ember"
        c.idx[melt] = np.minimum(c.idx[melt] + 1, 5)
        for x, y in run:
            c.mat[y, x], c.idx[y, x], c.alpha[y, x] = "ember", 3 if (x, y) == run[-1] else 2, 255
        out.append(c)
    return out


# ---------------------------------------------------------------- the boss blocks' LabPBR maps

# The Cast Lock, Keeper's Seal and Ascent Gate keep their #14 art; they get _n/_s maps like the Foundry stone.
BLOCK_PBR = {"cast_lock": "stone", "keeper_seal": "stone", "ascent_gate": "stone"}


def block_maps(block_dir) -> list[str]:
    """Writes <name>_n.png and <name>_s.png beside each block texture in BLOCK_PBR; returns the names."""
    import pbr
    from PIL import Image
    for name, kind in BLOCK_PBR.items():
        n, s = pbr.maps(Image.open(block_dir / f"{name}.png").convert("RGBA"), kind)
        n.save(block_dir / f"{name}_n.png")
        s.save(block_dir / f"{name}_s.png")
    return list(BLOCK_PBR)
