"""Fits ChatGPT-drawn sheets of block faces to the 16 px grid (tools/textures/README.md, docs/sprite-style.md).

General, no pack names here. A draft is a sheet of filled squares on magenta; each square, or a rectangle of it, becomes
a tile of the size asked for: every texel takes the ramp most of its cell is nearest to, and the shade its lightness has
within that ramp's share of the tile. Unlike sprite_fit there is no outline and no empty pixel: a face fills its square.

`fit_fine` is for a draft drawn finer than the grid (ChatGPT often draws a "16 px" texture at about 32): a median vote
loses its thin joints, cracks and inlay, so there a dark line or an accent material wins a texel from a share of it, and
a line that straddles two texels is thinned back to the one holding more of it.
"""
from __future__ import annotations

import numpy as np
from PIL import Image

from sprite_fit import Ramp, lab

Rect = tuple[float, float, float, float]
WHOLE: Rect = (0.0, 0.0, 1.0, 1.0)


def face(part: np.ndarray, ramps: list[Ramp], size: tuple[int, int] = (16, 16), rect: Rect = WHOLE,
         spread: tuple[float, float] = (3, 97)) -> np.ndarray:
    """The draft square `part` (or its `rect`, as shares of it) as a size[0] x size[1] RGB tile in `ramps`' colours."""
    family, shade = fit(part, ramps, size, rect, spread)
    out = np.zeros(family.shape + (3,))
    for k, r in enumerate(ramps):
        mine = family == k
        out[mine] = r[shade[mine]]
    return out.astype(np.uint8)


def fit(part: np.ndarray, ramps: list[Ramp], size: tuple[int, int] = (16, 16), rect: Rect = WHOLE,
        spread: tuple[float, float] = (3, 97)) -> tuple[np.ndarray, np.ndarray]:
    """As `face`, but as two size[1] x size[0] int grids: which of `ramps` each texel is, and its shade in that ramp (for
    drawings that keep a material per texel, such as pixel_style's Canvas)."""
    h, w = part.shape[:2]
    x0, y0, x1, y1 = round(rect[0] * w), round(rect[1] * h), round(rect[2] * w), round(rect[3] * h)
    px = part[y0:y1, x0:x1, :3]
    tw, th = size
    tile = np.zeros((th, tw, 3))
    for y in range(th):
        for x in range(tw):
            cell = px[px.shape[0] * y // th:px.shape[0] * (y + 1) // th, px.shape[1] * x // tw:px.shape[1] * (x + 1) // tw]
            tile[y, x] = np.median(cell.reshape(-1, 3), axis=0)
    flat = lab(tile.reshape(-1, 3))
    family = nearest(flat, ramps)
    return family.reshape(th, tw), shades(family, flat[:, 0], ramps, spread).reshape(th, tw)


def nearest(flat: np.ndarray, ramps: list[Ramp]) -> np.ndarray:
    """Which ramp each Lab colour belongs to: hue decides more than lightness does, so a shadow stays its material."""
    return np.stack([(((flat[:, None] - lab(r)[None]) * (0.45, 1, 1)) ** 2).sum(-1).min(1) for r in ramps]).argmin(0)


def shades(family: np.ndarray, light: np.ndarray, ramps: list[Ramp], spread: tuple[float, float]) -> np.ndarray:
    """Each texel's shade: its lightness stretched over its ramp, from the spread's low to high percentile of the
    texels of that ramp."""
    shade = np.zeros(family.shape, int)
    for k, r in enumerate(ramps):
        mine = family == k
        if not mine.any():
            continue
        low, high = np.percentile(light[mine], spread)
        share = np.clip((light[mine] - low) / max(14, high - low), 0, 1)
        shade[mine] = np.round(share * (len(r) - 1)).astype(int)
    return shade


def fit_fine(part: np.ndarray, ramps: list[Ramp], size: tuple[int, int] = (16, 16), accents: tuple[int, ...] = (),
             line: float = 12.0, take: float = 0.28, spread: tuple[float, float] = (3, 97),
             know: list[Ramp] | None = None) -> tuple[np.ndarray, np.ndarray]:
    """As `fit`, for a draft finer than the grid. Each draft pixel takes its nearest ramp (by `know`'s colours when
    given, one list a ramp: a glow told only by its bright shades, say); a texel takes the ramp most of its cell holds,
    unless one of `accents` (indices into `ramps`) holds `take` of it. Draft pixels darker than their ramp's median in
    the cell by `line` (Lab L) are a joint or crack, and from `take` of the cell they set the texel's lightness. A line
    or accent texel whose neighbour right or below won the same way from the same stroke (their shares under one texel
    together) gives way to it when it holds less."""
    h, w = part.shape[:2]
    tw, th = size
    flat = lab(part[..., :3].reshape(-1, 3).astype(float))
    fam = nearest(flat, know or ramps).reshape(h, w)
    light_px = flat[:, 0].reshape(h, w)
    family = np.zeros((th, tw), int)
    light = np.zeros((th, tw))
    base = np.zeros((th, tw, 2))  # the texel's majority (family, lightness), for a won texel that gives way
    won = np.zeros((th, tw))  # share of the cell that won it as a line or accent; 0 for a plain texel
    for y in range(th):
        for x in range(tw):
            ys, xs = slice(h * y // th, h * (y + 1) // th), slice(w * x // tw, w * (x + 1) // tw)
            f, lp = fam[ys, xs].ravel(), light_px[ys, xs].ravel()
            counts = np.bincount(f, minlength=len(ramps)) / f.size
            k = int(counts.argmax())
            base[y, x] = k, np.median(lp[f == k])
            family[y, x], light[y, x] = base[y, x]
            rival = [a for a in accents if a != k and counts[a] >= take]
            if rival:
                a = max(rival, key=lambda r: counts[r])
                family[y, x], light[y, x], won[y, x] = a, np.median(lp[f == a]), counts[a]
                continue
            dark = (f == k) & (lp < base[y, x, 1] - line)
            if dark.mean() >= take:
                light[y, x], won[y, x] = np.median(lp[dark]), dark.mean()
    for dy, dx in ((0, 1), (1, 0)):  # thin a stroke that straddles two texels back to one
        for y in range(th - dy):
            for x in range(tw - dx):
                a, b = (y, x), (y + dy, x + dx)
                if won[a] and won[b] and family[a] == family[b] and won[a] + won[b] < 1.0:
                    lose = a if won[a] < won[b] else b
                    family[lose], light[lose], won[lose] = int(base[lose][0]), base[lose][1], 0
    return family, shades(family.ravel(), light.ravel(), ramps, spread).reshape(th, tw)


def sheet(tile: np.ndarray, size: int = 16) -> Image.Image:
    """A tile smaller than the sheet sits at its top left; the rest repeats its last row and column, so no seam shows."""
    th, tw = tile.shape[:2]
    out = np.pad(tile, ((0, size - th), (0, size - tw), (0, 0)), mode="edge")
    return Image.fromarray(np.dstack([out, np.full((size, size), 255, np.uint8)]), "RGBA")
