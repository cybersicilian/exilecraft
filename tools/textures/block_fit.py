"""Fits ChatGPT-drawn sheets of block faces to the 16 px grid (tools/textures/README.md, docs/sprite-style.md).

General, no pack names here. A draft is a sheet of filled squares on magenta; each square, or a rectangle of it, becomes
a tile of the size asked for: every texel takes the ramp most of its cell is nearest to, and the shade its lightness has
within that ramp's share of the tile. Unlike sprite_fit there is no outline and no empty pixel: a face fills its square.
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
    # hue decides the ramp more than lightness does, so a shadow stays its own material
    far = np.stack([(((flat[:, None] - lab(r)[None]) * (0.45, 1, 1)) ** 2).sum(-1).min(1) for r in ramps])
    family = far.argmin(0)
    out = np.zeros((th * tw, 3))
    light = flat[:, 0]
    for k, r in enumerate(ramps):
        mine = family == k
        if not mine.any():
            continue
        low, high = np.percentile(light[mine], spread)
        share = np.clip((light[mine] - low) / max(14, high - low), 0, 1)
        out[mine] = r[np.round(share * (len(r) - 1)).astype(int)]
    return out.reshape(th, tw, 3).astype(np.uint8)


def sheet(tile: np.ndarray, size: int = 16) -> Image.Image:
    """A tile smaller than the sheet sits at its top left; the rest repeats its last row and column, so no seam shows."""
    th, tw = tile.shape[:2]
    out = np.pad(tile, ((0, size - th), (0, size - tw), (0, 0)), mode="edge")
    return Image.fromarray(np.dstack([out, np.full((size, size), 255, np.uint8)]), "RGBA")
