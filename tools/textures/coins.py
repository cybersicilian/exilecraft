#!/usr/bin/env python3
"""The pack's money (Exile Commons): three minted coins and the diamond chip, drawn by pixel_style's vanilla rules.

    python3 tools/textures/coins.py [--check] [--sheet out.png]

Ian (2026-11-29): "the coins should be gussied up", and the platinum coin became the diamond chip.

- A coin is a struck disc seen a little from above: an outline, a raised rim (lit top-left, shaded bottom-right),
  a field, a milled edge showing under it, a glint, and a stamped emblem so each coin reads by shape as well as
  colour: copper is holed like a cash coin, silver bears a crescent, gold a crown.
- The diamond chip is a small brilliant-cut gem: a table and crown facets above the girdle, a pavilion narrowing to
  the culet, lit from the top-left.
- Coin piles (the block a stack of coins sets down as): a heap of small coins (or chips) on top, stacked milled edges
  (or packed chips) on the sides.

Writes mods/exile-commons/src/main/resources/assets/exile_commons/textures/{item,block}/.
"""
from __future__ import annotations

import io
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pixel_style import N, Canvas, clumps, stamp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "mods/exile-commons/src/main/resources/assets/exile_commons/textures")

# Seven shades each, darkest first: 0 outline, 1 edge, 2 rim shadow, 3 field shadow, 4 field, 5 light, 6 glint.
RAMPS = {
    "copper": ["3d1d0e", "6b3418", "8e4a22", "a95c2b", "c87538", "e39a5a", "f8c79a"],
    "silver": ["2f323b", "5a5f6b", "7b808d", "989dab", "b8bdc8", "d9dde4", "f6f8fb"],
    "gold": ["4a2f06", "805610", "a87414", "c9921c", "e4b52e", "f6d55a", "fff2b0"],
    "diamond": ["0a2b2a", "0f514d", "177a73", "21a196", "3fcdbb", "84efdf", "e2fffa"],
}

# A coin in its metal's shades (digits) with '.' clear, 'F' the field and 'h' a hole. The body is shared; each
# coin stamps its emblem over the field (digits; '.' keeps the body).
BODY = [
    "................",
    ".....000000.....",
    "...0066665500...",
    "..066FFFFFF440..",
    "..06FFFFFFFF40..",
    ".06FFFFFFFFFF40.",
    ".05FFFFFFFFFF30.",
    ".05FFFFFFFFFF30.",
    ".04FFFFFFFFFF20.",
    ".044FFFFFFFF220.",
    ".0133FFFFFF2210.",
    ".02133222222120.",
    "..021212121210..",
    "...0021212100...",
    ".....000000.....",
    "................",
]
# The field: shade 4, a little lighter at the top-left, a few darker grains at the bottom-right.
FIELD = [
    "................",
    "................",
    "................",
    ".....5544444....",
    "....54444444....",
    "...5444444444...",
    "...4444444444...",
    "...4444444443...",
    "...4444444433...",
    "....44444433....",
    ".....443343.....",
    "................",
    "................",
    "................",
    "................",
    "................",
]

# Emblems in the metal's shades: lit (6, 5) on the top-left, shadow (2) cast to the bottom-right, 'h' a hole.
EMBLEMS = {
    "copper": [  # a cash coin: a raised square round a square hole
        "................",
        "................",
        "................",
        "................",
        "......6665......",
        "......6hh32.....",
        "......5hh32.....",
        "......53332.....",
        ".......2222.....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    "silver": [  # a crescent moon and a star
        "................",
        "................",
        "................",
        "................",
        "......6652......",
        ".....652........",
        ".....62....6....",
        ".....52...656...",
        ".....552...2....",
        "......5552......",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    "gold": [  # a crown
        "................",
        "................",
        "................",
        "................",
        "....6336336.....",
        "....65365365....",
        "....66556552....",
        "....55555542....",
        "....44444332....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
}

# The diamond chip, in its ramp's shades (digits) with '.' clear.
DIAMOND_CHIP = [
    "................",
    "................",
    "................",
    "....00000000....",
    "...0566665540...",
    "..056655554430..",
    ".05665555444320.",
    ".06666665555440.",
    "..0454443332210.",
    "...05443332210..",
    "....054332210...",
    ".....0543210....",
    "......05410.....",
    ".......000......",
    "................",
    "................",
]


def coin(metal: str) -> Canvas:
    art = [list(r) for r in BODY]
    for y in range(N):
        for x in range(N):
            if art[y][x] == "F":
                art[y][x] = FIELD[y][x] if FIELD[y][x] != "." else "4"
            e = EMBLEMS[metal][y][x]
            if e != "." and art[y][x] not in ".0":
                art[y][x] = e
    return digits(["".join(r) for r in art], metal)


def digits(art: list[str], material: str) -> Canvas:
    assert len(art) == N and all(len(r) == N for r in art), "art must be 16x16"
    c = Canvas(material, 0)
    for ch, mask in stamp(art).items():
        if ch.isdigit():
            c.set(mask, int(ch))
    c.clear(np.array([[ch in ".h" for ch in row] for row in art]))
    return c


# ---------------------------------------------------------------- piles

# A small coin on a pile's top, 5x5: shade offsets from the pile's base shade ('.' leaves the heap showing).
MINI_COIN = ["..000..", ".06650.", "0665540", "0654430", "0544320", ".04320.", "..000.."]
MINI_CHIP = [".00000.", "0666550", "0555430", ".04432.", "..043..", "...0..."]
TOP_SPOTS = [(0, 0), (8, 1), (4, 5), (12, 6), (0, 9), (8, 10), (4, 13), (12, 14)]
SIDE_SPOTS = [(1, 0), (9, 2), (5, 6), (13, 8), (1, 10), (9, 12), (5, 15)]


def pile_top(kind: str) -> Canvas:
    seed = sum(map(ord, kind)) + 1
    c = Canvas(kind, 3)
    return heap(kind, TOP_SPOTS, seed)


def heap(kind: str, spots, seed: int) -> Canvas:
    c = Canvas(kind, 2)
    c.set(np.ones((N, N), bool), clumps(seed, [1, 2, 2], [1, 2, 1]))
    art = MINI_CHIP if kind == "diamond" else MINI_COIN
    for (ox, oy) in spots:
        for y, row in enumerate(art):
            for x, ch in enumerate(row):
                if ch == ".":
                    continue
                px, py = (ox + x) % N, (oy + y) % N
                c.idx[py, px] = int(ch)
    return c


def pile_side(kind: str) -> Canvas:
    """Coins: stacked milled edges, each coin two rows (a lit ridge row and its shadow), staggered; chips heap."""
    seed = sum(map(ord, kind)) + 2
    c = Canvas(kind, 3)
    if kind == "diamond":
        return heap(kind, SIDE_SPOTS, seed)  # chips don't stack: the sides are more of the heap
    for y in range(N):
        offset = (y // 2) * 3 % 4
        for x in range(N):
            ridge = (x + offset) % 2 == 0
            c.idx[y, x] = (5 if ridge else 4) if y % 2 == 0 else (2 if ridge else 1)
    c.set(np.array([[(x + 5 * (y // 2)) % 11 == 0 and y % 2 == 0 for x in range(N)] for y in range(N)]), 6)
    _ = seed
    return c


ITEMS = {"copper_coin": lambda: coin("copper"), "silver_coin": lambda: coin("silver"),
         "gold_coin": lambda: coin("gold"), "diamond_chip": lambda: digits(DIAMOND_CHIP, "diamond")}
PILES = {"copper_coin_pile": "copper", "silver_coin_pile": "silver", "gold_coin_pile": "gold",
         "diamond_chip_pile": "diamond"}


def render_all() -> dict[str, bytes]:
    out = {}

    def png(c: Canvas) -> bytes:
        buf = io.BytesIO()
        c.render(RAMPS).save(buf, "PNG")
        return buf.getvalue()

    for name, make in ITEMS.items():
        out["item/" + name] = png(make())
    for name, kind in PILES.items():
        out["block/" + name + "_top"] = png(pile_top(kind))
        out["block/" + name + "_side"] = png(pile_side(kind))
    return out


def sheet(path: str, scale: int = 12) -> None:
    from PIL import Image
    imgs = [Image.open(io.BytesIO(b)) for b in render_all().values()]
    w = len(imgs) * (N * scale + 8)
    out = Image.new("RGBA", (w, N * scale), (58, 58, 58, 255))
    for i, im in enumerate(imgs):
        out.alpha_composite(im.resize((N * scale, N * scale), Image.NEAREST), (i * (N * scale + 8), 0))
    out.save(path)


def main() -> int:
    if "--sheet" in sys.argv:
        sheet(sys.argv[sys.argv.index("--sheet") + 1])
        return 0
    check = "--check" in sys.argv
    stale = []
    for name, data in render_all().items():
        path = os.path.join(OUT, name + ".png")
        if check:
            if not os.path.exists(path) or open(path, "rb").read() != data:
                stale.append(name)
            continue
        with open(path, "wb") as f:
            f.write(data)
    if stale:
        print("stale:", ", ".join(stale))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
