"""Exile Genomics item sprites (#54), original designs drawn by vanilla's item rules (tools/textures/README.md).

- Breeder's Loupe: a round lens in a copper ring, a wooden handle with a brass ferrule, lit from the top-left, each
  material rimmed in its own darkest shade; palette.json ramps only (copper, glass, brass, wood).

    python3 tools/textures/genomics_items.py
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from pixel_style import N, Canvas  # noqa: E402

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OUT = ROOT / "mods/exile-genomics/src/main/resources/assets/exile_genomics/textures/item"
RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]


def lit(dx: float, dy: float) -> float:
    """-1 (facing bottom-right, shadow) to 1 (facing top-left, light) for a surface normal (dx, dy)."""
    n = math.hypot(dx, dy) or 1.0
    return -(dx + dy) / (n * math.sqrt(2))


def loupe() -> Canvas:
    c = Canvas("copper", 0)
    c.alpha[:] = 0
    cx, cy, outer, inner = 6.0, 6.0, 5.6, 3.7

    def put(x: int, y: int, mat: str, shade: int) -> None:
        c.mat[y, x], c.idx[y, x], c.alpha[y, x] = mat, shade, 255

    # Handle first, so the ring overlaps its top: a two-pixel diagonal of wood, a brass ferrule where it meets the ring.
    for t in range(9, 16):
        for w, shade in ((0, 4), (1, 2)):
            x, y = t, t + w if t + w < N else t
            if x < N and y < N:
                put(x, y, "wood", shade if t < 15 else 1)
        if t < N - 1:
            put(t + 1, t, "wood", 5 if t < 14 else 1)
    for x, y, shade in ((9, 9, 5), (10, 9, 4), (9, 10, 3), (10, 10, 2), (11, 10, 1), (10, 11, 1)):
        put(x, y, "brass", shade)
    put(15, 15, "wood", 0)
    put(14, 15, "wood", 0)
    put(15, 14, "wood", 0)

    for y in range(N):
        for x in range(N):
            px, py = x + 0.5 - cx, y + 0.5 - cy
            d = math.hypot(px, py)
            if d > outer:
                continue
            if d >= inner:
                # The ring: lit on its top-left outer face, dark at the bottom-right; the outermost pixel is the rim.
                light = lit(px, py)
                shade = 3 + round(2 * light)
                if d >= outer - 0.75:
                    shade = 0 if light < 0.3 else 1
                elif d < inner + 0.6:
                    shade = max(1, shade - 1)  # the inner lip sits in the ring's shadow
                put(x, y, "copper", max(0, min(6, shade)))
            else:
                # The lens: clear glass, a glint top-left, darker toward the bottom-right edge of the ring.
                light = lit(px, py)
                shade = 3 + (1 if light > 0.4 else 0) - (1 if light < -0.5 and d > inner - 1.4 else 0)
                put(x, y, "glass", shade)
    for x, y in ((4, 4), (5, 4), (4, 5)):
        put(x, y, "glass", 5)
    put(6, 4, "glass", 4)
    return c


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    loupe().render(RAMPS).save(OUT / "breeders_loupe.png")


if __name__ == "__main__":
    main()
