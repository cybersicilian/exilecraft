#!/usr/bin/env python3
"""The pack's money (Exile Commons): four gems sealed in glass beads, drawn by pixel_style's vanilla rules.

    python3 tools/textures/coins.py [--check] [--sheet out.png]

Ian (2026-12-01): "four currency tiers, each represented by gems rather than metal coins (thinking like Stormlight
archive)". The garnet, topaz, sapphire and diamond beads replace the copper, silver and gold coins and the diamond
chip at the same worths (the code still calls the money "coins").

- A bead is a cut gem sealed in a round glass bead: an outline in the gem's dark shade, a pale shell (the gem's
  colour seen through clear glass, lit top-left with a caustic low right), a darker brilliant-cut gem in the middle
  (a lit table, crown facets falling into shadow bottom-right) and a glass glint at the top-left. The four differ by
  gem only, so each reads by colour: wine-red garnet, amber topaz, blue sapphire, the pack's calm diamond.
- Bead piles (the block a stack sets down as) follow the block rules and sit quietly in a room: beads heaped every
  which way, top and sides alike (round beads don't stack in courses), mid shades dominant, low contrast, no
  outlines, tiling. Each bead keeps one glint, so a pile still reads as glass.
- Ramps are palette.json's garnet, topaz, sapphire and diamond, and its glass for the glints.

Writes mods/exile-commons/src/main/resources/assets/exile_commons/textures/{item,block}/.
"""
from __future__ import annotations

import io
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pixel_style import N, Canvas, clumps, rng  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "mods/exile-commons/src/main/resources/assets/exile_commons/textures")

# Seven shades each, darkest first (the glass ramp has six). The gems' ramps sit at the diamond's calm saturation.
with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "palette.json")) as _f:
    _PALETTE = json.load(_f)["ramps"]
GEMS = ("garnet", "topaz", "sapphire", "diamond")
RAMPS = {k: _PALETTE[k] for k in GEMS + ("glass",)}

# The bead's silhouette (a 12 px circle) and the cut gem in its middle, in the gem's shades ('.' is the shell).
ROUND = [
    "................",
    "................",
    "......XXXX......",
    "....XXXXXXXX....",
    "...XXXXXXXXXX...",
    "...XXXXXXXXXX...",
    "..XXXXXXXXXXXX..",
    "..XXXXXXXXXXXX..",
    "..XXXXXXXXXXXX..",
    "..XXXXXXXXXXXX..",
    "...XXXXXXXXXX...",
    "...XXXXXXXXXX...",
    "....XXXXXXXX....",
    "......XXXX......",
    "................",
    "................",
]
CUT = ["................"] * 5 + [
    ".....222221.....",
    "....23455421....",
    "....24566531....",
    "....23454321....",
    "....12333211....",
    ".....111111.....",
] + ["................"] * 5
# The glass glint (glass shades) over the shell's lit top-left.
GLINT = {(5, 4): 5, (4, 5): 5, (5, 5): 4, (6, 4): 4}
SHELL, RIM = 5, 1


def bead(gem: str) -> Canvas:
    inside = np.array([[ch == "X" for ch in row] for row in ROUND])
    c = Canvas(gem, SHELL)
    c.clear(~inside)
    for y in range(N):
        for x in range(N):
            if not inside[y, x]:
                continue
            rim = any(not (0 <= y + dy < N and 0 <= x + dx < N and inside[y + dy, x + dx])
                      for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            dx, dy = x - 7.5, y - 7.5
            r = math.hypot(dx, dy)
            lit = -(dx + dy) / (r * math.sqrt(2))  # 1 toward the top-left, -1 toward the bottom-right
            if rim:
                s = RIM
            elif CUT[y][x] != ".":
                s = int(CUT[y][x])
            else:
                s = SHELL + round(0.9 * lit) + (1 if lit < -0.55 and r > 4.2 else 0)
            c.idx[y, x] = s
    for (x, y), shade in GLINT.items():
        c.idx[y, x] = shade
        c.mat[y, x] = "glass"
    return c


# ---------------------------------------------------------------- piles

# Piles are blocks, so they follow the block rules: no outlines, tiles seamlessly, mid shades dominant and low
# contrast so a pile sits quietly in a room. Shades used: 1 the shadow between beads, 2 a bead's shaded side, 3 its
# body, 4 its lit side, and one glass glint per bead.

def heap(gem: str, seed: int, count: int = 16) -> Canvas:
    """Beads lying every which way, overlapping, seen from above; drawn back to front, wrapping."""
    c = Canvas(gem, 1)
    c.set(np.ones((N, N), bool), clumps(seed, [1, 2], [2, 1]))
    r = rng(seed)
    pts = (np.stack(np.mgrid[0:4, 0:4], -1).reshape(-1, 2) * 4 + r.integers(0, 3, (16, 2)))[r.permutation(16)]
    for k, (cy, cx) in enumerate(pts[:count]):
        tone = int(r.choice([-1, 0, 0, 0, 1]))
        rad = 1.9 if k % 3 else 2.3
        for dy in range(-3, 4):
            for dx in range(-3, 4):
                if dx * dx + dy * dy > rad * rad:
                    continue
                lit = -(dx + dy)
                s = 3 + tone + (1 if lit >= 2 else -1 if lit <= -2 else 0)
                c.idx[(cy + dy) % N, (cx + dx) % N] = int(np.clip(s, 2, 4))
                c.mat[(cy + dy) % N, (cx + dx) % N] = gem
        gy, gx = (cy - 1) % N, (cx - 1) % N  # the bead's glint
        c.idx[gy, gx] = 3
        c.mat[gy, gx] = "glass"
    return c


# Topaz's ramp, like gold's, sits dark and saturated low down, so its piles are drawn one shade up.
LIFT = {"topaz": 1}


def lifted(c: Canvas, gem: str) -> Canvas:
    c.idx[c.mat == gem] += LIFT.get(gem, 0)
    return c


def pile_top(gem: str) -> Canvas:
    return lifted(heap(gem, sum(map(ord, gem)) + 1), gem)


def pile_side(gem: str) -> Canvas:
    return lifted(heap(gem, sum(map(ord, gem)) + 2, count=14), gem)


ITEMS = {g + "_bead": (lambda g=g: bead(g)) for g in GEMS}
PILES = {g + "_bead_pile": g for g in GEMS}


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
