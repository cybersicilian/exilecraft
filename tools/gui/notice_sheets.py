#!/usr/bin/env python3
"""The town notice board's papers and bare cork (Ian, 2026-12-16: "look more like a board than the crafting menu").

- `textures/entity/notice_board_sheets.png` (256x256), read by `reeve/client/NoticeBoardRenderer`:
  three tall posters (38x57) at x 0, 40, 80: aged buff with a ruled red border (wanted), plain laid paper with a ruled
  heading (a need), linen with a red band (relief); three torn slips (38x27) at y 60; two reading sheets (72x104) at
  y 92, plain then red-ruled; two wax seals (9x9: red "taken on", green "hand it in") and three pins (5x5).
- `textures/block/notice_board_cork.png` (16x16, tiles): the cork with nothing on it, under what the game pins up.

Colours are tools/textures/palette.json ramps, light from the top left. Deterministic.

    python3 tools/gui/notice_sheets.py           # write the textures
    python3 tools/gui/notice_sheets.py --check   # exit 1 if any is stale
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import satiscraftory_panels as kit  # noqa: E402
from satiscraftory_panels import Img, noise, ramp  # noqa: E402

OUT = kit.ROOT / "mods/exile-legends/src/main/resources/assets/exile_legends/textures"
CLEAR = (0, 0, 0, 0)


def paper(g: Img, x0: int, y0: int, w: int, h: int, mat: str, base: int, seed: int, tear: int = 12) -> None:
    """A sheet: laid face with age in clumps, lit top and left, shaded foot and right, nicked edges and a curled corner."""
    for y in range(h):
        for x in range(w):
            edge = min(x, y, w - 1 - x, h - 1 - y)
            n = noise(x, y, seed)
            shade = base - (1 if n < (16 if edge < 4 else 5) else 0)
            if y == 0 or x == 0:
                shade = base + 1 if n > 30 else base
            if y == h - 1 or x == w - 1:
                shade = base - 2
            g.put(x0 + x, y0 + y, ramp(mat, shade))
    for i in range(1, 2 * (w + h)):   # nicks out of the edge
        if noise(i * 2, seed * 2, 7) >= tear:
            continue
        if i < w - 1:
            g.put(x0 + i, y0 + h - 1, CLEAR)
            g.put(x0 + i, y0 + h - 2, ramp(mat, base - 2))
        elif 0 < i - w < h - 1:
            g.put(x0 + w - 1, y0 + i - w, CLEAR)
            g.put(x0 + w - 2, y0 + i - w, ramp(mat, base - 2))
    for k in range(4):                # the lower right corner lifts off the cork
        for x in range(4 - k):
            g.put(x0 + w - 1 - x, y0 + h - 1 - k, CLEAR if x + k < 3 else ramp(mat, base - 3))
    for k in range(3):
        g.put(x0 + w - 2 - k, y0 + h - 4 + k, ramp(mat, base + 1))


def rule(g: Img, x0: int, x1: int, y: int, col) -> None:
    """A printed rule: ink that did not take everywhere."""
    for x in range(x0, x1):
        if noise(x * 2, y * 2, 3) > 8:
            g.put(x, y, col)


def border(g: Img, x0: int, y0: int, x1: int, y1: int, col) -> None:
    rule(g, x0, x1, y0, col)
    rule(g, x0, x1, y1 - 1, col)
    for y in range(y0, y1):
        if noise(x0 * 2, y * 2, 5) > 8:
            g.put(x0, y, col)
            g.put(x1 - 1, y, col)


def seal(g: Img, x0: int, y0: int, mat: str) -> None:
    g.disc(x0 + 4.5, y0 + 4.5, 4.5, ramp(mat, 1))
    g.disc(x0 + 4.2, y0 + 4.2, 3.9, ramp(mat, 3))
    g.disc(x0 + 4.5, y0 + 4.5, 2.6, ramp(mat, 2))
    for x, y in ((4, 2), (3, 4), (4, 4), (5, 4), (4, 5), (4, 6)):   # the town's stamp
        g.put(x0 + x, y0 + y, ramp(mat, 4))
    g.put(x0 + 2, y0 + 1, ramp(mat, 5))
    g.put(x0 + 1, y0 + 2, ramp(mat, 5))


def pin(g: Img, x0: int, y0: int, mat: str) -> None:
    g.disc(x0 + 2.9, y0 + 2.9, 2.1, ramp("ink", 1))
    g.disc(x0 + 2.2, y0 + 2.2, 2.0, ramp(mat, 3))
    g.put(x0 + 1, y0 + 1, ramp(mat, 5))
    g.put(x0 + 3, y0 + 3, ramp(mat, 1))


def sheets() -> Img:
    g = Img(256, 256)
    red, ink = ramp("garnet", 3), ramp("parchment", 1)
    paper(g, 0, 0, 38, 57, "parchment", 5, 11)
    border(g, 2, 3, 36, 54, red)
    border(g, 5, 13, 33, 38, ramp("parchment", 2))
    paper(g, 40, 0, 38, 57, "linen", 4, 23)
    rule(g, 44, 74, 13, ink)
    rule(g, 44, 74, 45, ramp("linen", 2))
    paper(g, 80, 0, 38, 57, "linen", 5, 37)
    g.rect(82, 5, 116, 13, ramp("linen", 4))
    for y in (4, 13, 53):
        rule(g, 82, 116, y, red)
    for k, (mat, base) in enumerate((("parchment", 6), ("linen", 4), ("parchment", 5))):
        paper(g, k * 40, 60, 38, 27, mat, base, 41 + k, 18)
        rule(g, k * 40 + 3, k * 40 + 35, 69, ramp(mat, 3))
    for k, (mat, base) in enumerate((("parchment", 6), ("parchment", 5))):
        x = k * 76
        paper(g, x, 92, 72, 104, mat, base, 53 + k, 8)
        border(g, x + 3, 95, x + 69, 192, red if k else ramp("parchment", 2))
        rule(g, x + 8, x + 64, 106, red if k else ink)
        rule(g, x + 14, x + 58, 176, ramp("parchment", 3))
    seal(g, 160, 0, "garnet")
    seal(g, 170, 0, "foliage")
    pin(g, 160, 16, "brass")
    pin(g, 166, 16, "garnet")
    return g


def cork() -> Img:
    g = Img(16, 16)
    for y in range(16):
        for x in range(16):
            n = ((x * 7349 ^ y * 9151 ^ x * y * 31) * 2654435761 >> 13) % 100
            g.put(x, y, ramp("wood", 5 if n > 80 else 3 if n < 16 else 4))
    for x, y in ((2, 3), (9, 1), (13, 6), (5, 8), (11, 11), (3, 13), (14, 14), (7, 5)):   # the bark's dark flecks
        g.put(x, y, ramp("wood", 2))
        g.put((x + 1) % 16, (y + 1) % 16, ramp("wood", 3))
    return g


kit.OUT = OUT
kit.OUTPUTS.clear()
kit.OUTPUTS.update({"entity/notice_board_sheets.png": sheets, "block/notice_board_cork.png": cork})

if __name__ == "__main__":
    sys.exit(kit.main())
