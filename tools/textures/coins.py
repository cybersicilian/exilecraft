#!/usr/bin/env python3
"""The pack's money (Exile Commons): three minted coins and the diamond chip, drawn by pixel_style's vanilla rules.

    python3 tools/textures/coins.py [--check] [--sheet out.png]

Ian (2026-11-29): "the coins should be gussied up", and the platinum coin became the diamond chip.

- A coin is a struck disc seen a little from above: an outline, a raised rim (lit top-left, shaded bottom-right),
  a field, a milled edge showing under it, a glint, and a stamped emblem so each coin reads by shape as well as
  colour: copper is holed like a cash coin, silver bears a crescent, gold a crown.
- The diamond chip is a small brilliant-cut gem: a table and crown facets above the girdle, a pavilion narrowing to
  the culet, lit from the top-left.
- Coin piles (the block a stack of coins sets down as) follow the block rules and sit quietly in a room: overlapping
  coins (or chips) heaped every which way on top, coins stacked edge-on in staggered courses on the sides, mid shades
  dominant, low contrast, no outlines, tiling.
- Ramps are palette.json's copper, silver, gold and diamond (Ian, 2026-11-29 cohesion pass).

Writes mods/exile-commons/src/main/resources/assets/exile_commons/textures/{item,block}/.
"""
from __future__ import annotations

import io
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pixel_style import N, Canvas, clumps, rng, stamp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "mods/exile-commons/src/main/resources/assets/exile_commons/textures")

# Seven shades each, darkest first: 0 outline, 1 edge, 2 rim shadow, 3 field shadow, 4 field, 5 light, 6 glint.
# All four are palette.json's shared ramps: copper, silver (iron's neutral greys plus one brighter glint) and gold,
# and the diamond chip's gem ramp, calmer than vanilla's diamond (saturation about 0.55, not 0.8).
with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "palette.json")) as _f:
    _PALETTE = json.load(_f)["ramps"]
RAMPS = {k: _PALETTE[k] for k in ("copper", "silver", "gold", "diamond")}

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

# Piles are blocks, so they follow the block rules: no outlines, tiles seamlessly, mid shades dominant and low
# contrast so a pile sits quietly in a room. Shades used: 1 the shadow between coins, 2 a coin's lower rim, 3 its
# face, 4 its lit upper rim, 5 a rare glint.

def _disc(dx: int, dy: int, r: float) -> bool:
    return dx * dx + dy * dy <= r * r


def heap_top(kind: str, seed: int, count: int = 15) -> Canvas:
    """Coins (or chips) lying every which way, overlapping, seen from above; drawn back to front, wrapping."""
    c = Canvas(kind, 1)
    c.set(np.ones((N, N), bool), clumps(seed, [1, 2], [1, 2] if kind == "diamond" else [2, 1]))
    r = rng(seed)
    pts = (np.stack(np.mgrid[0:4, 0:4], -1).reshape(-1, 2) * 4 + r.integers(0, 3, (16, 2)))[r.permutation(16)]
    for k, (cy, cx) in enumerate(pts[:count]):
        tone = int(r.choice([-1, 0, 0, 0, 1]))
        if kind == "diamond":
            _chip(c, cx, cy, tone)
            continue
        rad = 2.3 if k % 3 else 2.7
        for dy in range(-3, 4):
            for dx in range(-3, 4):
                if not _disc(dx, dy, rad):
                    continue
                edge = not _disc(dx, dy, rad - 1)
                s = 3 + tone
                if edge and dx + dy <= -1:
                    s = 4 + tone
                elif edge and dx + dy >= 1:
                    s = 2
                c.idx[(cy + dy) % N, (cx + dx) % N] = int(np.clip(s, 2, 4))
        if kind == "copper":  # the cash coin's square hole
            c.idx[cy % N, cx % N] = 1
        if k % 5 == 0:  # a glint on the lit rim of a few coins
            c.idx[(cy - 2) % N, (cx - 1) % N] = 5
    return c


def _chip(c: Canvas, cx: int, cy: int, tone: int) -> None:
    """A small cut chip: a lit table, crown facets, a shadowed pavilion point and a notch of shadow under it."""
    shape = {(-1, -1): 5, (0, -1): 4, (1, -1): 4, (-1, 0): 4, (0, 0): 4, (1, 0): 3, (0, 1): 3,
             (-2, 0): 4, (2, -1): 3, (-1, 1): 3, (1, 1): 1, (0, 2): 1, (2, 0): 2}
    for (dx, dy), s in shape.items():
        c.idx[(cy + dy) % N, (cx + dx) % N] = int(np.clip(s + (tone if s in (3, 4) else 0), 1, 5))


# Copper's and gold's ramps sit dark and saturated low down (their mid shade is 4, not 3), so their piles are drawn
# one shade up: brighter, and calmer (gold's lower shades are its most saturated).
LIFT = {"copper": 1, "gold": 1}


def lifted(c: Canvas, kind: str) -> Canvas:
    c.idx += LIFT.get(kind, 0)
    return c


def pile_top(kind: str) -> Canvas:
    return lifted(heap_top(kind, sum(map(ord, kind)) + 1), kind)


def pile_side(kind: str) -> Canvas:
    """Coins stacked edge-on in courses two rows high (lit upper edge, face below), each coin a short run with its
    ends rounded off into the shadow between coins; courses staggered. Chips don't stack, so their sides are more
    of the heap."""
    seed = sum(map(ord, kind)) + 2
    if kind == "diamond":
        return heap_top(kind, seed, count=14)
    c = Canvas(kind, 1)
    r = rng(seed)
    for course in range(N // 2):
        y = course * 2
        widths = []
        while sum(widths) < N:
            widths.append(int(r.integers(5, 10)))
        widths[-1] -= sum(widths) - N  # the course closes exactly, so the face tiles
        if widths[-1] < 3:
            widths[-2] += widths.pop()
        x = int(r.integers(0, N))
        for w in widths:
            tone = int(r.choice([-1, 0, 0, 0, 1]))
            for i in range(w - 1):
                xx = (x + i) % N
                end = i in (0, w - 2)
                c.idx[y, xx] = int(np.clip((3 if end else 4) + tone, 2, 4))
                c.idx[y + 1, xx] = int(np.clip((2 if end else 3) + tone, 2, 3))
            c.idx[y, (x + w - 1) % N] = 2
            c.idx[y + 1, (x + w - 1) % N] = 1
            if tone > 0:
                c.idx[y, (x + 1) % N] = 5
            x += w
    return lifted(c, kind)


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
