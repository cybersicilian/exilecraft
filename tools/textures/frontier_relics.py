"""Exile Frontier's boss summons and drops (#250), drawn by vanilla's item rules for frontier_items.py.

Each replaces a vanilla placeholder with an original design on palette.json ramps, lit from the top-left and rimmed in
its own material's darkest shade:
- Cracked Tuning Fork (summons the Tolling Ring): an upright bellbronze fork, one tine snapped short and cracked.
- Storm Lens (calls the Gale Orrery): a round lens in a brass ring on a short brass handle, storm-grey cloud in it.
- Orrery Gimbal (the Orrery's drop): two brass rings, the inner one tilted on iron pivots, an iron hub.
- Regent's Ember (the Slag Regent's core): a slag-crusted lump split by glowing seams (heat, so ember is right).
- Cinderite Ingot: the pack's ingot drawing on its own cinder-red ramp, pitted like cooled slag.
- Kindled Crucible: the Keeper's Crucible blackened by the Nether's heat, melt brimming and running down its side.

And two blocks: the Descent Gate (#801), a cast-iron floor hatch over the drop to the layer below (the Undergarden). Its top is a lid in a
riveted frame with a four-spoked hand-wheel, the Nether's heat showing dull in the seam; its sides are the frame's
riveted flange over ribbed casting; its underside is coffered casting. And the Keeper's Crucible set down (#930), on
vanilla's cauldron model: a blackened-iron pot with a lit rim, a riveted brass band and dark feet, its inside in
shadow, still holding its melt (ember, crusted at the edge, brightest where it wells up).
"""
from __future__ import annotations

import numpy as np

from pixel_style import N, Canvas, bevel, clumps, grid, path, rng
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


# ---------------------------------------------------------------- Descent Gate (block)

YY, XX = GRID
RIVETS: list[Pixel] = [(0, 0), (15, 0), (0, 15), (15, 15)]


def rivet(c: Canvas, x: int, y: int) -> None:
    """A domed iron stud: lit pixel, its shadow below-right (wrapping, so corner studs tile into one)."""
    c.mat[y, x], c.idx[y, x] = "iron", 5
    c.mat[(y + 1) % N, (x + 1) % N], c.idx[(y + 1) % N, (x + 1) % N] = "iron", 1


def descent_gate_top() -> Canvas:
    c = Canvas("blackened_iron", 3)
    c.idx[:] = clumps(3101, [2, 3, 4], [2, 5, 2])
    frame = (XX < 2) | (XX > 13) | (YY < 2) | (YY > 13)
    seam = ~frame & ((XX == 2) | (XX == 13) | (YY == 2) | (YY == 13))
    lid = ~frame & ~seam
    label = np.where(frame, 1, np.where(lid, 2, 0))
    bevel(c, label, top=+1, left=+1, bottom=-1, right=-1, lo=1, hi=5, wrap=False)
    c.idx[seam] = 0
    heat = seam & ((YY == 13) | (XX == 13)) & ((XX + YY) % 3 != 0)  # the drop's heat, dull, on the shadow side
    c.mat[heat], c.idx[heat] = "ember", 0
    for x, y in RIVETS:
        rivet(c, x, y)
    # the hand-wheel: a raised iron rim and four spokes on a hub, lit by where each part faces
    cx = cy = 7.5
    r = np.hypot(XX - cx, YY - cy)
    rim = lid & (r >= 2.9) & (r <= 4.1)
    spokes = lid & (r < 2.9) & ((np.abs(XX - cx) < 1) | (np.abs(YY - cy) < 1))
    wheel = rim | spokes
    c.mat[wheel] = "iron"
    c.idx[rim] = by_angle(XX, YY, cx, cy, 2, 5)[rim]
    c.idx[lid & (r < 2.9) & ~spokes] = 1  # the lid seen between the spokes, in the wheel's shade
    c.idx[spokes] = 3
    c.idx[spokes & ((XX > cx) | (YY > cy))] = 2
    hub = lid & (r < 1)
    c.idx[hub] = 4
    c.idx[7, 7] = 5
    shadow = np.roll(np.roll(wheel, 1, 0), 1, 1) & lid & ~wheel  # the wheel's cast shadow on the lid
    c.idx[shadow] = 1
    return c


def descent_gate_side() -> Canvas:
    c = Canvas("blackened_iron", 3)
    c.idx[:] = clumps(3201, [2, 3, 4], [2, 5, 2])
    flange = YY < 3
    ribs = ~flange & ((XX % 8 == 3) | (XX % 8 == 4)) & (YY > 3) & (YY < 15)
    label = np.where(flange, 1, np.where(ribs, 2 + XX // 8, 0))
    c.mat[ribs], c.idx[ribs] = "iron", 2
    bevel(c, label, top=+1, left=+1, bottom=-1, right=-1, lo=1, hi=5)
    c.idx[np.roll(ribs, 1, 1) & ~ribs & ~flange] = 1  # each rib's shadow to its right
    c.idx[YY == 3] = 0      # the flange's joint
    c.idx[YY == 15] = 1     # the casting's foot in shadow
    for x in (1, 9):
        rivet(c, x, 1)
    return c


def descent_gate_bottom() -> Canvas:
    c = Canvas("blackened_iron", 2)
    c.idx[:] = clumps(3301, [1, 2, 3], [2, 5, 2])
    label, joint = grid(8)
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=1, hi=4)
    c.idx[joint] = 0
    for x in (3, 11):
        for y in (3, 11):
            rivet(c, x, y)
    return c


DESCENT_GATE = {"descent_gate_top": descent_gate_top, "descent_gate_side": descent_gate_side,
                "descent_gate_bottom": descent_gate_bottom}


def crucible_side() -> Canvas:
    c = Canvas("blackened_iron", 3)
    c.idx[:] = clumps(3401, [2, 3, 4], [2, 5, 2])
    c.idx[YY == 0] = 5                       # the rim's lip catches the light
    c.idx[YY == 1] = 4
    c.idx[YY == 2] = 0                       # the groove under the rim
    band = (YY >= 5) & (YY <= 7)             # the brass band, lit on top, shadowed below
    c.mat[band], c.idx[band] = "brass", 3
    c.idx[YY == 5] = 5
    c.idx[YY == 7] = 1
    c.idx[(YY == 8)] = 1                     # the band's shadow on the iron
    for x in (2, 7, 12):
        c.mat[6, x], c.idx[6, x] = "brass", 6
        c.mat[7, x + 1], c.idx[7, x + 1] = "brass", 0
    c.idx[(YY >= 13) & (YY <= 15)] = np.clip(c.idx[(YY >= 13) & (YY <= 15)] - 1, 1, 5)  # the feet, in shadow
    c.idx[YY == 13] = 0
    c.idx[:, 0] = np.maximum(c.idx[:, 0], 2)
    c.idx[:, 15] = np.minimum(c.idx[:, 15], 2)
    return c


def crucible_top() -> Canvas:
    c = Canvas("blackened_iron", 3)
    c.idx[:] = clumps(3501, [3, 4], [3, 2])
    ring = (XX < 2) | (XX > 13) | (YY < 2) | (YY > 13)
    c.idx[~ring] = 0                         # unseen: the model shows only the rim
    c.idx[ring & ((YY == 0) | (XX == 0))] = 5
    c.idx[ring & ((YY == 15) | (XX == 15))] = 2
    c.idx[~ring & grow(ring) & ((YY == 2) | (XX == 2))] = 1   # the rim's inner edge, in the pot's shadow
    return c


def crucible_inner() -> Canvas:
    c = Canvas("blackened_iron", 1)
    r = np.hypot(XX - 7.5, YY - 7.5)
    c.idx[:] = np.where(r > 6, 3, np.where(r > 4, 2, 1))
    c.idx[(clumps(3601, [0, 1], [4, 1]) == 1) & (r > 4)] -= 1
    return c


def crucible_bottom() -> Canvas:
    c = Canvas("blackened_iron", 1)
    c.idx[:] = clumps(3701, [0, 1, 2], [2, 5, 2])
    return c


def crucible_melt() -> Canvas:
    c = Canvas("ember", 2)
    c.idx[:] = clumps(3801, [1, 2, 3], [2, 5, 3], grain=2)
    r = np.hypot(XX - 7.5, YY - 7.5)
    c.idx[r < 3] = np.clip(c.idx[r < 3] + 1, 0, 4)     # it wells up brightest at the middle
    c.idx[(XX + 2 * YY) % 11 == 0] = 0                  # dark crust drifting on it
    for x, y in ((5, 6), (9, 8), (7, 10)):
        c.idx[y, x] = 5
    return c


CRUCIBLE = {"keepers_crucible_side": crucible_side, "keepers_crucible_top": crucible_top,
            "keepers_crucible_inner": crucible_inner, "keepers_crucible_bottom": crucible_bottom,
            "keepers_crucible_melt": crucible_melt}


# ---------------------------------------------------------------- the boss blocks' LabPBR maps

# The Cast Lock, Keeper's Seal and Ascent Gate keep their #14 art; they get _n/_s maps like the Foundry stone.
BLOCK_PBR = {"cast_lock": "stone", "keeper_seal": "stone", "ascent_gate": "stone"}


def block_maps(block_dir, ramps: dict[str, list[str]]) -> list[str]:
    """Draws the Descent Gate's faces, then writes <name>_n.png and <name>_s.png beside each block texture in
    BLOCK_PBR and the gate's; returns the names."""
    import pbr
    from PIL import Image
    for name, fn in {**DESCENT_GATE, **CRUCIBLE}.items():
        fn().render(ramps).save(block_dir / f"{name}.png")
    for name, kind in {**BLOCK_PBR, **{n: "metal" for n in {**DESCENT_GATE, **CRUCIBLE}}}.items():
        n, s = pbr.maps(Image.open(block_dir / f"{name}.png").convert("RGBA"), kind)
        n.save(block_dir / f"{name}_n.png")
        s.save(block_dir / f"{name}_s.png")
    return list(BLOCK_PBR) + list(DESCENT_GATE) + list(CRUCIBLE)
