"""Pixel style: draw original 16x16 textures by Mojang's construction rules.

This is not a recolour. Designs say *what* is drawn (brick courses, board seams, a cog, a crack's path, a door's
panes) and this module draws it the way vanilla blocks are drawn, rules measured from vanilla's own textures:
- Light from the top-left: a unit's top row and left column are its brightest shades; its bottom row is a shadow
  shade and its right column one step down (stone_bricks: 6 on top, 2 above the mortar).
- Mortar, seams and grooves are the darkest one or two shades, 1 px wide.
- Faces are clumpy noise over three shades (mid most common), never dithering or gradients.
- 5 to 7 shades per material; no outlines on blocks; everything tiles (all neighbours wrap).

A drawing is a grid of (material, shade index) pairs plus alpha; `render` maps it through each material's ramp
(hex colours, darkest first). General: no pack names here. Designs live in designs.py.
"""
from __future__ import annotations

import numpy as np
from PIL import Image

N = 16


class Canvas:
    def __init__(self, material: str, shade: int = 0):
        self.mat = np.full((N, N), material, dtype=object)
        self.idx = np.full((N, N), shade, dtype=int)
        self.alpha = np.full((N, N), 255, dtype=int)

    def set(self, mask: np.ndarray, shade, material: str | None = None):
        self.idx[mask] = shade[mask] if isinstance(shade, np.ndarray) else shade
        if material:
            self.mat[mask] = material

    def shift(self, mask: np.ndarray, by: int, lo: int = 0, hi: int = 99):
        self.idx[mask] = np.clip(self.idx[mask] + by, lo, hi)

    def clear(self, mask: np.ndarray):
        self.alpha[mask] = 0

    def render(self, ramps: dict[str, list[str]]) -> Image.Image:
        out = np.zeros((N, N, 4), dtype=np.uint8)
        for y in range(N):
            for x in range(N):
                ramp = ramps[self.mat[y, x]]
                h = ramp[int(np.clip(self.idx[y, x], 0, len(ramp) - 1))]
                out[y, x] = [int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), self.alpha[y, x]]
        return Image.fromarray(out, "RGBA")


# ---------------------------------------------------------------- noise

def rng(seed: int) -> np.random.Generator:
    return np.random.default_rng(seed)


def clumps(seed: int, levels: list[int], weights: list[float], grain: float = 1.0, shape=(N, N)) -> np.ndarray:
    """Clumpy noise: smoothed random field, cut into `levels` by rank so each level covers its weight exactly.
    grain 0 = salt-and-pepper, 1 = vanilla stone's 1-3 px clumps, 2+ = broad blotches."""
    f = rng(seed).random(shape)
    for _ in range(int(round(grain))):
        f = (f * 2 + np.roll(f, 1, 0) + np.roll(f, -1, 0) + np.roll(f, 1, 1) + np.roll(f, -1, 1)) / 6
    f += rng(seed + 1).random(shape) * 0.08
    order = np.argsort(f, axis=None)
    out = np.empty(f.size, dtype=int)
    cuts = np.round(np.cumsum([0] + list(weights)) / sum(weights) * f.size).astype(int)
    for lv, a, b in zip(levels, cuts[:-1], cuts[1:]):
        out[order[a:b]] = lv
    return out.reshape(shape)


def streaks(seed: int, axis: int, levels: list[int], weights: list[float], run=(2, 6), shape=(N, N)) -> np.ndarray:
    """Grain: runs of one shade along `axis` (1 = horizontal like planks, 0 = vertical like bark)."""
    r = rng(seed)
    out = np.empty(shape, dtype=int)
    p = np.array(weights) / sum(weights)
    lines, length = (shape[0], shape[1]) if axis == 1 else (shape[1], shape[0])
    for i in range(lines):
        j = 0
        while j < length:
            n, lv = r.integers(run[0], run[1] + 1), r.choice(levels, p=p)
            for k in range(j, min(j + n, length)):
                if axis == 1:
                    out[i, k] = lv
                else:
                    out[k, i] = lv
            j += n
    return out


# ---------------------------------------------------------------- layout: units separated by joints

def courses(rows: list[tuple[int, list[int], int]]) -> tuple[np.ndarray, np.ndarray]:
    """Running-bond layout. Each row is (height incl. its 1 px bottom joint, unit widths incl. each 1 px right
    joint, x offset). Returns (unit label per pixel, joint mask). Heights and widths must sum to 16."""
    label = np.zeros((N, N), dtype=int)
    joint = np.zeros((N, N), dtype=bool)
    y, uid = 0, 1
    for h, widths, off in rows:
        x = 0
        for w in widths:
            for dx in range(w):
                for dy in range(h):
                    label[y + dy, (off + x + dx) % N] = uid
                joint[y:y + h, (off + x + w - 1) % N] = True
            x += w
            uid += 1
        joint[y + h - 1, :] = True
        y += h
    label[joint] = 0
    return label, joint


def grid(cell: int) -> tuple[np.ndarray, np.ndarray]:
    """Square tiles of `cell` px (joint included)."""
    return courses([(cell, [cell] * (N // cell), 0)] * (N // cell))


def edges(label: np.ndarray, wrap: bool = True):
    """Per-unit boundary masks (top, left, bottom, right): pixels of a unit whose neighbour is another unit or a
    joint. wrap=False treats the texture's own border as continuing the unit (door halves, which meet each other
    rather than tiling)."""
    lab = label if wrap else np.pad(label, 1, mode="edge")

    def other(dy, dx):
        o = (np.roll(lab, (dy, dx), (0, 1)) != lab) & (lab > 0)
        return o if wrap else o[1:-1, 1:-1]
    return other(1, 0), other(0, 1), other(-1, 0), other(0, -1)


def bevel(c: Canvas, label: np.ndarray, top=+2, left=+1, bottom=-1, right=0, lo=1, hi=99, wrap=True):
    """Vanilla's lighting of raised units: brighten the top row and left column, darken the bottom row."""
    t, l, b, r = edges(label, wrap)
    c.shift(r & ~t, right, lo, hi)
    c.shift(b, bottom, lo, hi)
    c.shift(l & ~b, left, lo, hi)
    c.shift(t, top, lo, hi)


def per_unit(c: Canvas, label: np.ndarray, seed: int, choices=(-1, 0, 0, 1)):
    """Vary each unit's overall tone by a step (fired bricks and boards are never all alike)."""
    r = rng(seed)
    for u in np.unique(label[label > 0]):
        c.shift(label == u, int(r.choice(choices)), 1)


# ---------------------------------------------------------------- strokes and stamps

def path(points: list[tuple[int, int]]) -> np.ndarray:
    """1 px 8-connected polyline through (x, y) points, wrapping."""
    m = np.zeros((N, N), dtype=bool)
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        n = max(abs(x1 - x0), abs(y1 - y0), 1)
        for i in range(n + 1):
            m[round(y0 + (y1 - y0) * i / n) % N, round(x0 + (x1 - x0) * i / n) % N] = True
    return m


def crack(c: Canvas, points, groove: int = 0, lip: int | None = None, lip_by: int = -1):
    """Draw a crack: a groove line, with the pixel below-right of each step one shade darker (its shadow)."""
    m = path(points)
    shadow = np.roll(np.roll(m, 1, 0), 1, 1) & ~m
    c.shift(shadow, lip_by, 1)
    c.set(m, groove)
    return m


def stamp(art: list[str]) -> dict[str, np.ndarray]:
    """Hand-drawn 16x16 ASCII art -> one mask per character (except '.', which means 'leave alone')."""
    assert len(art) == N and all(len(r) == N for r in art), "stamp art must be 16x16"
    chars = {ch for row in art for ch in row} - {"."}
    return {ch: np.array([[row[x] == ch for x in range(N)] for row in art]) for ch in chars}


def rings(cx: float, cy: float, p: float = 4.0) -> np.ndarray:
    """Distance from a centre in a rounded-square metric (p=2 circle, large p square), for log ends."""
    y, x = np.mgrid[0:N, 0:N]
    return (np.abs(x - cx) ** p + np.abs(y - cy) ** p) ** (1 / p)


def cells(seed: int, count: int) -> tuple[np.ndarray, np.ndarray]:
    """Wrapping Voronoi plates: (plate label, 1 px border mask) for crusts, flagstones and crazed glazes."""
    pts = rng(seed).random((count, 2)) * N
    y, x = np.mgrid[0:N, 0:N] + 0.5
    d = np.full((count, N, N), np.inf)
    for i, (px, py) in enumerate(pts):
        for ox in (-N, 0, N):
            for oy in (-N, 0, N):
                d[i] = np.minimum(d[i], np.hypot(x - px - ox, y - py - oy))
    label = d.argmin(0) + 1
    border = (np.roll(label, -1, 0) != label) | (np.roll(label, -1, 1) != label)
    return np.where(border, 0, label), border
