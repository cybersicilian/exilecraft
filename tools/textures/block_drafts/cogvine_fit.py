#!/usr/bin/env python3
"""Fits block_drafts/cogvine.png (three cutout tiles on magenta: sprout, grown, burning) to 16 px textures with
transparency: each texel is clear when most of its cell is magenta, else the median of its non-magenta pixels."""
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "../../../mods/exile-frontier/src/main/resources/assets/exile_frontier/textures/block")
NAMES = ("cogvine_sprout", "cogvine_grown", "cogvine_burning")


def magenta(px: np.ndarray) -> np.ndarray:
    r, g, b = (px[..., i].astype(int) for i in range(3))
    return (r > 180) & (b > 180) & (g < 110)


def fit(tile: np.ndarray, size: int = 16) -> np.ndarray:
    h, w = tile.shape[:2]
    out = np.zeros((size, size, 4), np.uint8)
    for y in range(size):
        for x in range(size):
            cell = tile[y * h // size:(y + 1) * h // size, x * w // size:(x + 1) * w // size, :3].reshape(-1, 3)
            keep = cell[~magenta(cell)]
            if len(keep) < 0.45 * len(cell):
                continue
            out[y, x, :3] = np.median(keep, axis=0)
            out[y, x, 3] = 255
    return out


def main() -> None:
    img = np.asarray(Image.open(os.path.join(HERE, "cogvine.png")).convert("RGB"))
    h, w = img.shape[:2]
    for i, name in enumerate(NAMES):
        third = img[:, i * w // 3:(i + 1) * w // 3]
        solid = ~magenta(third)
        ys, xs = np.where(solid)
        tile = third[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
        side = max(tile.shape[:2])
        tile = third[ys.min():ys.min() + side, xs.min():xs.min() + side]
        path = os.path.join(OUT, name + ".png")
        Image.fromarray(fit(tile)).save(path)
        print(path)


if __name__ == "__main__":
    sys.exit(main())
