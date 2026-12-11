"""Ore grains in vanilla's grammar: general, with no pack names in it.

Measured from vanilla's stone ores (2026-12-10, after Ian: "the ores look like shit"): an ore face is six to nine
small rounded grains spread evenly over the tile, each two to four pixels across, lit from the top-left inside the
grain itself (its top-left pixels the bright shades, its bottom-right the dark ones) and with a few lone shades
mixed in, so a grain reads as a lump set into the rock rather than a sticker on it. No outline and no cast shadow:
a grain's own dark lower rim is what sinks it into the stone, so the same grains work on any host rock.

    m = grains(seed, count=7, radius=(1.2, 2.0))      # Grains: mask, light, glint
    paint(canvas, m, "coal_ramp", lift=1)            # shade 1-4 by light, 5 on glints

`grains` returns where the grains are; `paint` shades them on a Canvas from pixel_style with a 6-shade ramp
(darkest first). `speckle` puts a companion mineral's single pixels inside the grains (patina, quartz, pyrite).
"""
from __future__ import annotations

from dataclasses import dataclass

import numpy as np

from pixel_style import N, Canvas


@dataclass
class Grains:
    mask: np.ndarray    # bool (N, N): a grain covers the pixel
    light: np.ndarray   # float (N, N): +1 a grain's top-left .. -1 its bottom-right
    glint: np.ndarray   # bool (N, N): the brightest pixel of some grains


def scatter(r: np.random.Generator, count: int, spacing: float) -> list[np.ndarray]:
    """Up to `count` grain centres at least `spacing` apart on the torus (dart throwing), so grains spread evenly."""
    pts: list[np.ndarray] = []
    for _ in range(4000):
        if len(pts) >= count:
            break
        p = r.integers(0, N, 2)
        if all(np.hypot(*np.minimum(np.abs(p - q), N - np.abs(p - q))) >= spacing for q in pts):
            pts.append(p)
    return pts


def grains(seed: int, count: int = 7, radius=(1.2, 2.0), stretch=(1.0, 1.0), rough: float = 0.6,
           spacing: float = 4.6, glint: float = 0.5) -> Grains:
    """Rounded grains of radius `radius` (min, max px), drawn out by `stretch` (dy, dx; >1 elongates along that
    axis), their edges broken by `rough`, kept inside the tile so a face does not cut a grain in half. `glint` is the
    share of grains that get one glinting pixel at their top-left."""
    r = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    mask = np.zeros((N, N), bool)
    light = np.zeros((N, N))
    gl = np.zeros((N, N), bool)
    for p in scatter(r, count, spacing):
        ry, rx = r.uniform(*radius) * stretch[0], r.uniform(*radius) * stretch[1]
        cy = np.clip(p[0] + r.uniform(-.5, .5), ry - .2, N - 1 - ry + .2)
        cx = np.clip(p[1] + r.uniform(-.5, .5), rx - .2, N - 1 - rx + .2)
        dy, dx = (yy - cy) / ry, (xx - cx) / rx
        m = (dy ** 2 + dx ** 2 < 1.0 + rough * (r.random((N, N)) - 0.5)) & ~mask
        if not m.any():
            continue
        mask |= m
        light[m] = (-(dy + dx) / 2)[m]
        if r.random() < glint:
            ys, xs = np.nonzero(m)
            k = np.argmax(light[ys, xs])
            gl[ys[k], xs[k]] = True
    return Grains(mask, light, gl)


def paint(c: Canvas, g: Grains, ramp: str, seed: int, lift: int = 0, rim: int = 1, jitter: bool = True):
    """Shade grains on `c` with a 6-shade ramp: 4 at a grain's lit top-left, 3 and 2 across it, `rim` (1, or 0 for
    a deeper socket) at its bottom-right, 5 on glints; `jitter` swaps a few pixels a shade up or down as vanilla's
    grains do. `lift` raises every shade (a dark mineral on a dark rock still needs to read)."""
    r = np.random.default_rng(seed)
    shade = np.where(g.light > 0.45, 4, np.where(g.light > 0.0, 3, np.where(g.light > -0.45, 2, 1)))
    if jitter:
        shade = shade + r.choice([-1, 0, 0, 0, 1], size=(N, N))
    shade = np.clip(shade + lift, min(rim, 1 + lift), 4 + lift)
    c.alpha[g.mask] = 255
    c.set(g.mask, shade, ramp)
    c.set(g.glint & g.mask, 5)


def speckle(c: Canvas, g: Grains, ramp: str, share: float, shade: int, seed: int):
    """A companion mineral's single pixels in about `share` of the grain pixels, glints left alone."""
    r = np.random.default_rng(seed)
    pick = g.mask & ~g.glint & (r.random((N, N)) < share)
    c.set(pick, shade, ramp)
