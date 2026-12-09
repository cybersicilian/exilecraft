"""The cloud deck's underside texture (Exile Wilderness `client/sky/CloudDeck`, docs/welkin.md § The cloud layer).

A seamless, soft field of billows: periodic value noise in three octaves, the broadest four features across the
tile. `CloudDeck.TILE` stretches the tile over 768 blocks, so its features are 50 to 200 blocks wide. Nothing in
it is finer than about 16 texels. That keeps the layer from aliasing into a moiré lattice toward the horizon (the
streaky 64 px tile it replaces did, Ian's screenshot 2026-12-07). The vertex colour carries the shade and the cover;
the texture only adds texture, from 0.84 to 1.0 grey, fully opaque.

    python3 tools/textures/cloud_deck.py            # writes the texture in place
    python3 tools/textures/cloud_deck.py --preview  # also a 3x3 tiled preview in the scratch dir given
"""
from __future__ import annotations

import argparse
import math
import random
from pathlib import Path

from PIL import Image

SIZE = 128
OUT = Path(__file__).resolve().parents[2] / (
    "mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures/environment/cloud_deck.png")
# (features across the tile, weight); each period divides SIZE, so the tile repeats seamlessly.
OCTAVES = ((4, 0.4), (8, 0.35), (16, 0.25))
LOW, HIGH = 0.84, 1.0
SEED = 0x5EED3


def lattice(period: int, rng: random.Random) -> list[list[float]]:
    return [[rng.random() for _ in range(period)] for _ in range(period)]


def smooth(t: float) -> float:
    return t * t * t * (t * (t * 6 - 15) + 10)


def sample(grid: list[list[float]], period: int, x: float, y: float) -> float:
    gx, gy = x * period / SIZE, y * period / SIZE
    x0, y0 = int(math.floor(gx)), int(math.floor(gy))
    fx, fy = smooth(gx - x0), smooth(gy - y0)
    x1, y1 = (x0 + 1) % period, (y0 + 1) % period
    x0, y0 = x0 % period, y0 % period
    top = grid[y0][x0] + (grid[y0][x1] - grid[y0][x0]) * fx
    bottom = grid[y1][x0] + (grid[y1][x1] - grid[y1][x0]) * fx
    return top + (bottom - top) * fy


def field() -> list[list[float]]:
    rng = random.Random(SEED)
    grids = [(period, weight, lattice(period, rng)) for period, weight in OCTAVES]
    raw = [[sum(w * sample(g, p, x + 0.5, y + 0.5) for p, w, g in grids) for x in range(SIZE)] for y in range(SIZE)]
    lo = min(min(r) for r in raw)
    hi = max(max(r) for r in raw)
    # Billows: the bright tops rounded, the dark seams between them narrow, as a cloud base looks from below.
    return [[1 - (1 - (v - lo) / (hi - lo)) ** 1.25 for v in row] for row in raw]


def render() -> Image.Image:
    im = Image.new("RGBA", (SIZE, SIZE))
    px = im.load()
    for y, row in enumerate(field()):
        for x, v in enumerate(row):
            g = round(255 * (LOW + (HIGH - LOW) * v))
            px[x, y] = (g, g, g, 255)
    return im


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", type=Path, help="directory for a 3x3 tiled preview")
    args = ap.parse_args()
    im = render()
    im.save(OUT)
    print(f"wrote {OUT} ({SIZE}x{SIZE})")
    if args.preview:
        tiled = Image.new("RGBA", (SIZE * 3, SIZE * 3))
        for i in range(3):
            for j in range(3):
                tiled.paste(im, (i * SIZE, j * SIZE))
        path = args.preview / "cloud_deck_tiled.png"
        tiled.resize((SIZE * 6, SIZE * 6), Image.BILINEAR).save(path)
        print(f"preview {path}")


if __name__ == "__main__":
    main()
