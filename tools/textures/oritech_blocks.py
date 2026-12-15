#!/usr/bin/env python3
"""Oritech's storage blocks, raw blocks, dust blocks, gem blocks, ores and resource nodes, redrawn as one family.

Upstream draws these as smooth HD gradients (40-255 colours); here each is an original design drawn by
pixel_style's vanilla rules, on palette.json ramps (one ramp per material, shared by its ore, raw block, dust and
storage block):
- Metals are plated faces with bevelled seams, each metal its own plate layout: steel wide riveted plates in
  running bond, nickel four pillowed tiles with glints, electrum stacked ingots, platinum a raised frame round a
  sunken panel, duratium diagonal armour strakes, silicon a wafer of small dies, biosteel grown cell plates.
- Raw blocks are clumped nuggets (Voronoi lumps, each lit by its slope to the top-left); dust blocks heaped grain with
  ridge crests and shadows; biomass packed fibre; plastic a moulded sheet and layered sheets.
- Gems are faceted: adamant a brilliant cut, energite a lattice of rhombs, fluxite staggered prisms.
- Ores take the host stone from vanilla's own texture (stone, deepslate, end stone, bedrock for resource nodes)
  and add our clusters, by habit: nuggets, flakes, shards or grains. Vanilla minerals on resource nodes take their
  shades from vanilla's ore pixels (sprite_kit.ramp_from_rgb).

    python3 tools/textures/oritech_blocks.py                      # write the textures
    python3 tools/textures/oritech_blocks.py --sheet review.png   # and a vanilla / before / after review sheet
    python3 tools/textures/oritech_blocks.py --check              # exit 1 if any texture is stale

Deterministic: every design has a fixed seed. Run from the repository root.
"""
from __future__ import annotations

import argparse
import io
import json
import os
import subprocess
import sys
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(__file__))
from pixel_style import N, Canvas, bevel, cells, clumps, rng, streaks  # noqa: E402
from sprite_kit import ramp_from_rgb  # noqa: E402
from vanilla_kit import VanillaJar  # noqa: E402

Mask = np.ndarray
Ramps = dict[str, list[str]]
Design = Callable[[], Image.Image]

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
OUT = ROOT / "mods/oritech/common/src/main/resources/assets/oritech/textures/block"
YY, XX = np.mgrid[0:N, 0:N]


def roll(m: np.ndarray, dy: int, dx: int) -> np.ndarray:
    return np.roll(np.roll(m, dy, 0), dx, 1)


# ---------------------------------------------------------------- layouts: (unit label, joint mask)

def frame_joint() -> Mask:
    """The block's own seam: last row and column, so placed blocks read as separate plates."""
    return (YY == N - 1) | (XX == N - 1)


def bands(heights: list[int], seams: list[list[int]] | None = None) -> tuple[np.ndarray, Mask]:
    """Horizontal courses of plates; course i has vertical seams at the columns `seams[i]` (none: one plate)."""
    label = np.zeros((N, N), int)
    joint = np.zeros((N, N), bool)
    y, uid = 0, 1
    for i, h in enumerate(heights):
        cols = sorted(seams[i]) if seams else []
        seg = np.searchsorted(cols, XX[y:y + h], side="left") % max(len(cols), 1) if cols else 0
        label[y:y + h] = uid + seg
        for x in cols:
            joint[y:y + h, x] = True
        joint[y + h - 1, :] = True
        uid += max(len(cols), 1)
        y += h
    return np.where(joint, 0, label), joint


def grid_cells(cell: int) -> tuple[np.ndarray, Mask]:
    label = (YY // cell) * (N // cell) + XX // cell + 1
    joint = (YY % cell == cell - 1) | (XX % cell == cell - 1)
    return np.where(joint, 0, label), joint


def diagonal_strakes(width: int) -> tuple[np.ndarray, Mask]:
    """Armour strakes running bottom-left to top-right; tiles when `width` divides 16."""
    k = (XX + YY) % N
    joint = k % width == width - 1
    return np.where(joint, 0, k // width + 1), joint


def inset_panel(border: int) -> tuple[np.ndarray, Mask]:
    """A raised frame (label 1) round a sunken panel (label 2), seamed from each other and the block edge."""
    d = np.maximum(np.abs(XX - 7), np.abs(YY - 7))
    seam = frame_joint() | (d == 7 - border)
    return np.where(seam, 0, np.where(d < 7 - border, 2, 1)), seam


def lumps(seed: int, count: int, erode: float = 0.0) -> tuple[np.ndarray, Mask]:
    """Wrapping Voronoi lumps, the seams optionally widened at random into gaps."""
    label, border = cells(seed, count)
    near = roll(border, 1, 0) | roll(border, 0, 1)
    gap = border | (near & (rng(seed + 9).random((N, N)) < erode))
    return np.where(gap, 0, label), gap


# ---------------------------------------------------------------- shared drawing

def plate(mat: str, label: np.ndarray, joint: Mask, face: np.ndarray, sink: Mask | None = None) -> Canvas:
    """A metal face: `face` shades on the units, lit top-left, dark 1 px seams. `sink` units are recessed (lit
    from the inner bottom-right, shadowed under the top seam)."""
    c = Canvas(mat, 1)
    c.set(~joint, face)
    raised = label * (~sink if sink is not None else True)
    bevel(c, raised, top=+2, left=+1, bottom=-1, right=-1, lo=2, hi=6)
    if sink is not None:
        bevel(c, label * sink, top=-2, left=-1, bottom=+1, right=+1, lo=1, hi=6)
    c.set(joint, np.where(rng(sum(map(ord, mat))).random((N, N)) < 0.7, 1, 0))
    return c


def glint(c: Canvas, x: int, y: int, length: int, shade: int = 6):
    """A '/' highlight, as on vanilla's gold and diamond blocks."""
    for i in range(length):
        c.idx[(y - i) % N, (x + i) % N] = shade


def rivet(c: Canvas, x: int, y: int):
    c.idx[y, x] = 6
    c.idx[(y + 1) % N, (x + 1) % N] = 2


def facets(c: Canvas, region: np.ndarray, shades: dict[int, int], seams: Mask, seed: int, seam_shade: int = 1):
    """Gem facets: each region one tone with a sparse step of clumpy variation; seams 1 px dark."""
    wob = clumps(seed, [-1, 0, 1], [1, 8, 1], grain=1)
    for k, s in shades.items():
        m = (region == k) & ~seams
        c.idx[m] = np.clip(s + wob[m], 1, 6)
    c.idx[seams] = seam_shade


# ---------------------------------------------------------------- metals

def steel_block() -> Canvas:
    seams = [[15], [7]]
    label, joint = bands([8, 8], seams)
    c = plate("steel", label, joint, streaks(11, 1, [3, 4, 5], [2, 6, 2], run=(3, 8)))
    for k, (x,) in enumerate(seams):
        for dx in (2, -4):
            for y in (8 * k + 2, 8 * k + 5):
                rivet(c, (x + dx) % N, y)
    return c


def nickel_block() -> Canvas:
    label, joint = grid_cells(8)
    c = plate("nickel", label, joint, clumps(21, [3, 4, 5], [2, 6, 2], grain=2))
    for ox, oy in ((0, 0), (8, 8)):
        glint(c, ox + 2, oy + 5, 3)
    for ox, oy in ((8, 0), (0, 8)):
        glint(c, ox + 3, oy + 4, 2, 5)
    return c


def electrum_block() -> Canvas:
    label, joint = bands([5, 5, 6], [[7], [12], [2]])
    c = plate("electrum", label, joint, clumps(31, [3, 4, 5], [3, 5, 2], grain=2))
    for gx, gy, n in ((3, 2, 2), (10, 7, 3), (6, 12, 2)):
        glint(c, gx, gy, n)
    return c


def platinum_block() -> Canvas:
    label, joint = inset_panel(3)
    c = plate("platinum", label, joint, clumps(41, [3, 4, 5], [2, 6, 2], grain=2), sink=label == 2)
    glint(c, 5, 9, 3, 5)
    return c


def duratium_block() -> Canvas:
    label, joint = diagonal_strakes(8)
    c = plate("duratium", label, joint, streaks(51, 0, [3, 4, 5], [2, 6, 2], run=(3, 7)))
    return c


def prometheum_block() -> Canvas:
    label, joint = bands([4, 8, 4], [[11], [3, 12], [7]])
    c = plate("prometheum", label, joint, clumps(81, [3, 4, 5], [2, 6, 2], grain=2))
    glint(c, 5, 8, 3, 6)
    glint(c, 12, 2, 2, 6)
    return c


def silicon_block() -> Canvas:
    label, joint = grid_cells(4)
    face = clumps(61, [3, 4], [6, 4], grain=2)
    c = plate("silicon", label, joint, face)
    sheen = ((XX + YY) % N >= 9) & ((XX + YY) % N <= 10) & ~joint
    c.shift(sheen, +1, 1, 6)
    return c


def biosteel_block() -> Canvas:
    label, gap = lumps(71, 7)
    c = plate("biosteel", label, gap, clumps(71, [3, 4, 5], [2, 6, 2], grain=2))
    moss = gap & (clumps(72, [0, 1], [6, 4], grain=2) == 1)
    c.set(moss, np.where(rng(73).random((N, N)) < 0.5, 1, 2), "foliage")
    return c


def plastic_block_top() -> Canvas:
    label = np.where(frame_joint(), 0, 1)
    c = plate("plastic", label, frame_joint(), clumps(81, [4, 5], [4, 6], grain=3))
    inner = np.maximum(np.abs(XX - 7), np.abs(YY - 7)) == 4
    c.idx[inner & (YY < 7) & (XX < 11)] = 3
    c.idx[inner & ((YY == 11) | (XX == 11))] = 6
    return c


def plastic_block_side() -> Canvas:
    label, joint = bands([3, 5, 3, 5])
    c = plate("plastic", label, joint, clumps(82, [4, 5], [5, 5], grain=3))
    c.set(joint, 2)
    return c


# ---------------------------------------------------------------- raw blocks, dust, biomass

def dome_wrap(label: np.ndarray) -> np.ndarray:
    """Per-lump chamfer distance to the lump's edge (1 on the rim), wrapping, for rounded nuggets."""
    h = (label > 0).astype(int)
    cur = label > 0
    for k in range(2, N):
        same = [np.roll(label, sh, ax) == label for sh, ax in ((1, 0), (-1, 0), (1, 1), (-1, 1))]
        cur = cur & np.roll(cur, 1, 0) & np.roll(cur, -1, 0) & np.roll(cur, 1, 1) & np.roll(cur, -1, 1)
        cur &= same[0] & same[1] & same[2] & same[3]
        if not cur.any():
            break
        h[cur] = k
    return h


def raw_block(mat: str, seed: int, count: int, round_: float = 1.0, glints: int = 0) -> Canvas:
    """Clumped nuggets: each lump lit by its slope toward the top-left (rim light, bottom-right shadow) and, with
    `round_`, by its height; 1 px dark gaps between."""
    label, gap = lumps(seed, count)
    h = dome_wrap(label)
    slope = h - roll(h, 1, 1)
    t = 3 + np.clip(slope, -2, 1) + round_ * (h >= 3) + (clumps(seed, [-1, 0, 1], [1, 6, 1], grain=1))
    c = Canvas(mat, 1)
    c.set(~gap, np.clip(np.round(t), 1, 5).astype(int))
    r = rng(seed + 1)
    for u in np.unique(label[label > 0]):
        c.shift(label == u, int(r.choice([-1, 0, 0, 1])), 1, 5)
    tops = (slope > 0) & (h == 1) & (r.random((N, N)) < 0.5)
    c.idx[tops] = np.minimum(c.idx[tops] + 1, 6)
    for _ in range(glints):
        ys, xs = np.nonzero(h >= 2)
        i = int(r.integers(0, len(ys)))
        c.idx[ys[i], xs[i]] = 6
    c.set(gap, np.where(r.random((N, N)) < 0.35, 0, 1))
    return c


def tone(c: Canvas, lut: list[int]) -> Canvas:
    """Re-step a drawing's shades through `lut` (old index -> new): drops a material a shade and squeezes its
    contrast without redrawing it."""
    c.idx = np.asarray(lut)[np.clip(c.idx, 0, len(lut) - 1)]
    return c


def heaped(mat: str, seed: int, ridges: int, lit: int = 5) -> Canvas:
    """Heaped grain: fine clumps with dune crests (light) over their shadows (dark), and a few bright grains."""
    c = Canvas(mat, 3)
    c.set(np.ones((N, N), bool), clumps(seed, [2, 3, 4], [2, 5, 3], grain=1))
    r = rng(seed + 1)
    for _ in range(ridges):
        x, y, n = int(r.integers(0, N)), int(r.integers(0, N)), int(r.integers(3, 6))
        xs = (x + np.arange(n)) % N
        c.idx[y, xs] = lit - 1
        c.idx[(y + 1) % N, (xs + 1) % N] = 2
        c.idx[(y - 1) % N, (x + n // 2) % N] = lit + 1
    grains = r.random((N, N)) < 0.04
    c.idx[grains & (c.idx == 3)] = lit
    return c


def biomass_block() -> Canvas:
    c = Canvas("biomass", 3)
    c.set(np.ones((N, N), bool), clumps(91, [1, 2, 3], [2, 5, 3], grain=1))
    r = rng(92)
    for _ in range(14):  # straw: short '\' fibres, lit end first, with a shadow under
        x, y, n = int(r.integers(0, N)), int(r.integers(0, N)), int(r.integers(2, 4))
        for i in range(n):
            c.idx[(y + i) % N, (x + i) % N] = 5 if i == 0 else 4
        c.idx[(y + n) % N, (x + n - 1) % N] = 0
    return c


# ---------------------------------------------------------------- gems

def adamant_block() -> Canvas:
    """A brilliant cut: an octagonal table, crown facets out to a lit frame."""
    c = Canvas("adamant", 4)
    u, v = XX - 7.5, YY - 7.5
    table = (np.abs(u) <= 3.5) & (np.abs(v) <= 3.5) & (np.abs(u) + np.abs(v) <= 5)
    region = np.where(table, 0, np.where(np.abs(v) >= np.abs(u), np.where(v < 0, 1, 3), np.where(u < 0, 2, 4)))
    ring = table & ~(roll(table, 1, 0) & roll(table, -1, 0) & roll(table, 0, 1) & roll(table, 0, -1))
    diag = (np.abs(np.abs(u) - np.abs(v)) < 0.6) & ~table
    facets(c, region, {0: 4, 1: 5, 2: 4, 3: 2, 4: 3}, ring | diag, 101, seam_shade=2)
    c.idx[0, :], c.idx[:, 0], c.idx[N - 1, :], c.idx[1:, N - 1] = 6, 5, 1, 2
    glint(c, 5, 8, 4)
    return c


def energite_block() -> Canvas:
    """A harlequin of large rhombs (one centred, its neighbours meeting at the corners), each split into four
    lit-to-shadowed facets."""
    c = Canvas("energite", 3)
    u, v = XX - 7.5, YY - 7.5
    corner = np.abs(u) + np.abs(v) > 8
    u = np.where(corner, u - np.sign(u) * 8, u)
    v = np.where(corner, v - np.sign(v) * 8, v)
    rh = np.abs(u) + np.abs(v)
    region = np.where(v < 0, np.where(u < 0, 1, 2), np.where(u < 0, 3, 4))
    seams = (rh > 7) | (np.abs(u) < 0.6) & (rh < 4) | (np.abs(v) < 0.6) & (rh < 4)
    facets(c, region, {1: 5, 2: 4, 3: 3, 4: 2}, seams, 111, seam_shade=1)
    c.idx[(np.abs(u) < 0.6) & (np.abs(v) < 0.6)] = 6
    glint(c, 3, 6, 3)
    return c


def fluxite_block() -> Canvas:
    """Staggered hexagonal prisms pointing up: a lit left face, a ridge, a shadowed right face."""
    c = Canvas("fluxite", 3)
    region = np.zeros((N, N), int)
    seams = np.zeros((N, N), bool)
    for x0, w, tip in ((0, 5, 3), (5, 5, 11), (10, 6, 6)):
        xs = np.arange(x0, x0 + w)
        cx = x0 + (w - 1) / 2
        for x in xs:
            k = (YY[:, 0] - np.abs(x - cx).round().astype(int) - tip) % N
            seams[:, x] |= k == 0
            side = 1 if x < cx - 0.5 else (2 if x <= cx + 0.5 else 3)
            region[:, x] = np.where(k < 2, 4, side)
        seams[:, x0 + w - 1] = True
    facets(c, region, {1: 5, 2: 4, 3: 2, 4: 6}, seams, 121, seam_shade=1)
    return c


# ---------------------------------------------------------------- ores and resource nodes

HABITS: dict[str, list[list[str]]] = {  # compact cluster shapes (5-8 px over 3-4 px), by mineral habit
    "nugget": [[".##.", "####", ".##."], [".##", "###", "##."], ["##.", "###", ".##"], [".#.", "###", "##."]],
    "flake": [[".###", "###."], ["###.", ".###"], ["##.", "###", "..#"], [".##", "###", "#.."]],
    "shard": [[".#", "##", "##", "#."], ["#.", "##", "##", ".#"], [".#", "##", "##", "##"], ["#.", "##", "##"]],
    "grain": [[".#.", "###"], ["##.", ".##"], ["#.", "##", ".#"], ["##", "##"]],
}


def _piece(art: list[str]) -> Mask:
    m = np.zeros((N, N), bool)
    for dy, row in enumerate(art):
        for dx, ch in enumerate(row):
            m[dy, dx] = ch == "#"
    return m


def cluster_mask(seed: int, habit: str, count: int) -> list[Mask]:
    """`count` compact clusters of one habit, each clear of the others and of their lips by a pixel, placed by a
    fixed seed (wrapping, so ores tile)."""
    r = rng(seed)
    taken = np.zeros((N, N), bool)
    out: list[Mask] = []
    tries = 0
    while len(out) < count and tries < 2000:
        tries += 1
        art = HABITS[habit][int(r.integers(0, len(HABITS[habit])))]
        m = roll(_piece(art), int(r.integers(0, N)), int(r.integers(0, N)))
        grown = m | roll(m, 1, 0) | roll(m, 0, 1) | roll(m, 1, 1)  # the cluster and its lip
        halo = grown | roll(grown, 1, 0) | roll(grown, -1, 0) | roll(grown, 0, 1) | roll(grown, 0, -1)
        if (halo & taken).any():
            continue
        taken |= grown
        out.append(m)
    return out


def ore_overlay(mat: str, seed: int, habit: str, count: int, levels: int = 7) -> tuple[Canvas, Mask]:
    """Clusters as vanilla builds them, each shaded on its own: a light top-left pixel, lit top/left rims, a mid
    body and a dark bottom-right pixel. Returns the overlay and the lip: host pixels
    below and below-right of each cluster, to be darkened so it reads as embedded."""
    s = lambda i: int(round(i * (levels - 1) / 6))  # noqa: E731  (7-shade indices onto a shorter ramp)
    c = Canvas(mat, s(3))
    c.alpha[:] = 0
    lip = np.zeros((N, N), bool)
    r = rng(seed + 5)
    placed = cluster_mask(seed, habit, count)
    assert len(placed) == count, f"{mat}: only {len(placed)} of {count} clusters fit"
    for m in placed:
        top, left = m & ~roll(m, 1, 0), m & ~roll(m, 0, 1)
        bottom, right = m & ~roll(m, -1, 0), m & ~roll(m, 0, -1)
        idx = np.where(clumps(int(r.integers(0, 999)), [3, 4], [1, 2]) == 3, s(3), s(4))
        idx[(top | left) & ~(bottom | right)] = s(5)
        idx[(bottom | right) & ~(top | left)] = s(3)
        ys, xs = np.nonzero(m)
        k = np.argmin(ys + xs), np.argmax(ys + xs)
        idx[ys[k[0]], xs[k[0]]] = s(6)
        idx[ys[k[1]], xs[k[1]]] = s(2)
        c.idx[m], c.alpha[m] = idx[m], 255
        lip |= (roll(m, 1, 0) | roll(m, 1, 1)) & ~m
    return c, lip


def calm(host: Image.Image, keep: float, lift: float = 0.0) -> Image.Image:
    """The host with its contrast scaled by `keep` about its mean, raised by `lift` (same pixels, same shade
    count), so a busy dark stone such as bedrock lets every mineral read, coal included."""
    a = np.asarray(host.convert("RGBA")).astype(float)
    mean = a[..., :3].reshape(-1, 3).mean(0) + lift
    a[..., :3] = mean + (a[..., :3] - mean) * keep
    return Image.fromarray(np.uint8(np.round(a)), "RGBA")


def on_host(host: Image.Image, overlay: tuple[Canvas, Mask], ramps: Ramps, steps: int = 2) -> Image.Image:
    """Clusters on the host stone; each lip pixel takes the host's own colour `steps` shades darker."""
    a = np.asarray(host.crop((0, 0, N, N)).convert("RGBA")).copy()
    cols = np.unique(a[..., :3].reshape(-1, 3), axis=0)
    order = cols[np.argsort(cols @ np.array([0.299, 0.587, 0.114]))]
    rank = {tuple(c): i for i, c in enumerate(order)}
    canvas, lip = overlay
    for y, x in zip(*np.nonzero(lip)):
        a[y, x, :3] = order[max(rank[tuple(a[y, x, :3])] - steps, 0)]
    out = Image.fromarray(a, "RGBA")
    out.alpha_composite(canvas.render(ramps))
    return out


VANILLA_MINERALS = ("diamond", "emerald", "iron", "lapis", "redstone")  # shades taken from vanilla's ore pixels
PALETTE_MINERALS = {"coal": "blackened_iron", "copper": "copper", "gold": "gold"}  # the pack's own ramps


def mineral_ramps(jar: VanillaJar) -> Ramps:
    """Shades of vanilla's own minerals: the coloured (for coal, the dark) pixels where each ore differs from stone."""
    stone = np.asarray(jar.texture("block/stone"), float)[..., :3]
    out: Ramps = {}
    for m in VANILLA_MINERALS:
        ore = np.asarray(jar.texture(f"block/{m}_ore"), float)[..., :3]
        mx, mn = ore.max(-1), ore.min(-1)
        own = (mx - mn) / np.maximum(mx, 1) > 0.18  # the mineral, not its grey matrix
        px = ore[(np.abs(ore - stone).sum(-1) > 30) & own]
        out[f"v_{m}"] = ramp_from_rgb(px, n=5, sat_cap=0.75, lo=0.14, hi=0.88, span=0.8)
    return out


NODE_HABIT = {"coal": "nugget", "copper": "nugget", "diamond": "shard", "emerald": "shard", "gold": "nugget",
              "iron": "nugget", "lapis": "flake", "redstone": "grain", "nickel": "nugget", "platinum": "flake",
              "uranium": "shard"}


# ---------------------------------------------------------------- the set

def designs(jar: VanillaJar, ramps: Ramps) -> dict[str, Design]:
    def flat(fn: Callable[[], Canvas]) -> Design:
        return lambda: fn().render(ramps)

    def ore(host: str, mat: str, seed: int, habit: str, count: int, keep: float = 1.0, lift: float = 0.0) -> Design:
        over = lambda: ore_overlay(mat, seed, habit, count, len(ramps[mat]))  # noqa: E731
        return lambda: on_host(calm(jar.texture(f"block/{host}"), keep, lift), over(), ramps)

    out: dict[str, Design] = {
        "steel_block": flat(steel_block), "nickel_block": flat(nickel_block),
        "electrum_block": flat(electrum_block), "platinum_block": flat(platinum_block),
        "duratium_block": flat(duratium_block), "prometheum_block": flat(prometheum_block),
        "silicon_block": flat(silicon_block),
        "biosteel_block": flat(biosteel_block), "plastic_block_top": flat(plastic_block_top),
        "plastic_block_side": flat(plastic_block_side),
        "raw_nickel_block": flat(lambda: raw_block("nickel", 131, 8)),
        "raw_platinum_block": flat(lambda: raw_block("platinum", 132, 6, round_=0.0, glints=3)),
        "raw_uranium_block": flat(lambda: tone(raw_block("uranium", 133, 11, glints=4), [1, 1, 2, 2, 3, 4, 5])),
        "uranium_dust_block": flat(lambda: tone(heaped("uranium", 141, 7), [1, 1, 1, 2, 3, 3, 4])),
        "biomass_block": flat(biomass_block),
        "adamant_block": flat(adamant_block), "energite_block": flat(energite_block),
        "fluxite_block": flat(fluxite_block),
        "nickel_ore": ore("stone", "nickel", 151, "nugget", 5),
        "deepslate_nickel_ore": ore("deepslate", "nickel", 152, "nugget", 5),
        "deepslate_platinum_ore": ore("deepslate", "platinum", 153, "flake", 5),
        "endstone_platinum_ore": ore("end_stone", "platinum", 154, "flake", 5),
        "deepslate_uranium_ore": ore("deepslate", "uranium", 155, "shard", 5),
    }
    for i, m in enumerate(NODE_HABIT):
        mat = f"v_{m}" if m in VANILLA_MINERALS else PALETTE_MINERALS.get(m, m)
        out[f"resource_node_{m}"] = ore("bedrock", mat, 161 + i, NODE_HABIT[m], 6, keep=0.5, lift=22)
    return out


def load_ramps(jar: VanillaJar) -> Ramps:
    ramps: Ramps = json.loads((HERE / "palette.json").read_text())["ramps"]
    return {**ramps, **mineral_ramps(jar)}


# ---------------------------------------------------------------- review

def before(name: str) -> Image.Image | None:
    rel = (OUT / f"{name}.png").relative_to(ROOT)
    got = subprocess.run(["git", "-C", str(ROOT), "show", f"HEAD:{rel}"], capture_output=True)
    return Image.open(io.BytesIO(got.stdout)).convert("RGBA") if got.returncode == 0 else None


def tiled(im: Image.Image, scale: int) -> Image.Image:
    t = Image.new("RGBA", (N * 3, N * 3))
    for i in range(3):
        for j in range(3):
            t.paste(im.crop((0, 0, N, N)), (i * N, j * N))
    return t.resize((N * 3 * scale, N * 3 * scale), Image.NEAREST)


def review(jar: VanillaJar, made: dict[str, Image.Image], scale: int = 8, pairs_per_row: int = 3) -> Image.Image:
    refs = ["iron_block", "gold_block", "raw_iron_block", "diamond_ore", "deepslate_iron_ore"]
    cw, lab, gap = N * 3 * scale, 16, 10
    names = list(made)
    rows = 1 + (len(names) + pairs_per_row - 1) // pairs_per_row
    width = max(len(refs), pairs_per_row * 2) * (cw + gap) + pairs_per_row * gap
    sheet = Image.new("RGBA", (width, rows * (cw + lab + gap)), (34, 34, 38, 255))
    d = ImageDraw.Draw(sheet)
    for i, r in enumerate(refs):
        sheet.alpha_composite(tiled(jar.texture(f"block/{r}"), scale), (i * (cw + gap), 0))
        d.text((i * (cw + gap), cw + 2), f"vanilla {r}", fill=(230, 230, 230, 255))
    for k, n in enumerate(names):
        ox = (k % pairs_per_row) * (2 * (cw + gap) + gap)
        oy = (1 + k // pairs_per_row) * (cw + lab + gap)
        old = before(n)
        if old is not None:
            sheet.alpha_composite(tiled(old, scale), (ox, oy))
        sheet.alpha_composite(tiled(made[n], scale), (ox + cw + gap, oy))
        d.text((ox, oy + cw + 2), f"{n}: before | after", fill=(230, 230, 230, 255))
    return sheet


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--jar", help="Minecraft 1.21.1 client jar (default: launcher folder or Gradle cache)")
    ap.add_argument("--sheet", type=Path, help="write a vanilla / before / after review sheet here")
    ap.add_argument("--scale", type=int, default=8)
    ap.add_argument("--check", action="store_true", help="exit 1 if any texture differs from what would be built")
    args = ap.parse_args()
    jar = VanillaJar.find(args.jar)
    ramps = load_ramps(jar)
    made = {name: fn() for name, fn in designs(jar, ramps).items()}
    stale = []
    for name, im in made.items():
        path = OUT / f"{name}.png"
        if path.exists() and np.array_equal(np.asarray(Image.open(path).convert("RGBA")), np.asarray(im)):
            continue
        stale.append(name)
        if not args.check:
            im.save(path)
    if args.sheet:
        review(jar, made, args.scale).save(args.sheet)
    print(f"{len(made)} textures, {len(stale)} {'stale' if args.check else 'written'}")
    if args.check and stale:
        sys.exit(1)


if __name__ == "__main__":
    main()
