#!/usr/bin/env python3
"""Running water's particles (Exile Wilderness, docs/worldgen.md § Water, "Running water"): foam, spray, bubbles, a
leaf and a twig, drawn pixel by pixel by vanilla's particle rules (small sprites, no outlines, lit from the top left).

    python3 tools/textures/stream_particles.py [--check] [--sheet out.png]

- Foam lies flat on a pool, seen from above: four frames from a dense puff that loosens, breaks into clumps and thins
  to flecks. White over palette.json's glass ramp, the shaded edge bottom right.
- Spray is a droplet and a finer one; a bubble is a ring, a fleck of froth a few dots.
- The leaves are drawn in grey like vanilla's leaves, and tinted in the game by the foliage where they land (a
  quarter of them withered brown): a lobed oak-ish leaf and a smaller round one. The twig is a forked stick in the
  wood ramp with a pale broken end.

Writes mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures/particle/stream_*.png; the particle
definitions beside them (particles/stream_*.json) list the frames.
"""
from __future__ import annotations

import io
import json
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures/particle")

with open(os.path.join(HERE, "palette.json")) as _f:
    _RAMPS = json.load(_f)["ramps"]


def _rgba(hex_colour: str, alpha: int = 255) -> tuple[int, int, int, int]:
    return int(hex_colour[0:2], 16), int(hex_colour[2:4], 16), int(hex_colour[4:6], 16), alpha


GLASS, WOOD = _RAMPS["glass"], _RAMPS["wood"]
WATER = {"W": _rgba("ffffff", 240), "w": _rgba(GLASS[5], 225), "b": _rgba(GLASS[4], 200), "s": _rgba(GLASS[3], 150)}
LEAF = {"H": _rgba("d6d6d6"), "L": _rgba("b8b8b8"), "M": _rgba("969696"), "D": _rgba("707070")}
BARK = {"e": _rgba(WOOD[6]), "t": _rgba(WOOD[3]), "T": _rgba(WOOD[2]), "d": _rgba(WOOD[1])}

SPRITES: dict[str, tuple[dict[str, tuple[int, int, int, int]], list[str]]] = {
    "stream_foam_0": (WATER, [
        "..wwww..",
        ".wWWWWw.",
        "wWWWWWWw",
        "wWWWwWWb",
        "wWWWWWWb",
        ".wWWWWb.",
        "..bwbbs.",
        "...ss...",
    ]),
    "stream_foam_1": (WATER, [
        "..ww.w..",
        ".wWWwWw.",
        "wWWbWWWb",
        "wWWWw.Wb",
        ".wWbWWWb",
        ".wWWWwb.",
        "..bb.bs.",
        "........",
    ]),
    "stream_foam_2": (WATER, [
        ".ww...w.",
        "wWWb.wWb",
        "wWb...b.",
        ".b..ww..",
        "...wWWb.",
        ".w.wWWb.",
        "wWb.bb..",
        ".b......",
    ]),
    "stream_foam_3": (WATER, [
        ".w......",
        "wb....w.",
        "......Wb",
        "..w.....",
        ".......w",
        ".wb..w..",
        "........",
        "....b...",
    ]),
    "stream_spray_0": (WATER, [
        ".Wb.",
        "WWbs",
        "bbs.",
        ".s..",
    ]),
    "stream_spray_1": (WATER, [
        "....",
        ".Wb.",
        ".bs.",
        "....",
    ]),
    "stream_bubble_0": (WATER, [
        ".wb.",
        "W..b",
        "b..s",
        ".bs.",
    ]),
    "stream_bubble_1": (WATER, [
        ".w..",
        "wWb.",
        ".b.w",
        "...b",
    ]),
    "stream_leaf_0": (LEAF, [
        "...HL...",
        "..HLDM..",
        ".HLLDLM.",
        "..HLDM..",
        ".HLLDLM.",
        "HLLLDLMM",
        ".LMMDMM.",
        "....D...",
    ]),
    "stream_leaf_1": (LEAF, [
        "........",
        "....HL..",
        "...HLLM.",
        "..HLDLM.",
        "..LDLM..",
        "..DMM...",
        ".D......",
        "........",
    ]),
    "stream_twig": (BARK, [
        "......et",
        ".....tTd",
        "..t.tTd.",
        "...tTd..",
        "...Td...",
        "..td....",
        ".tTd....",
        "etd.....",
    ]),
}


def draw(palette: dict[str, tuple[int, int, int, int]], rows: list[str]) -> Image.Image:
    img = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        assert len(row) == img.width, row
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), palette[ch])
    return img


def render_all() -> dict[str, bytes]:
    out = {}
    for name, (palette, rows) in SPRITES.items():
        buf = io.BytesIO()
        draw(palette, rows).save(buf, "PNG")
        out[name] = buf.getvalue()
    return out


def sheet(path: str) -> None:
    """Every sprite at 16x on stream blue, the leaves again tinted plains green."""
    scale, cell = 16, 8 * 16 + 8
    images = [draw(*spec) for spec in SPRITES.values()]
    img = Image.new("RGBA", (cell * len(images), cell * 2), (40, 90, 140, 255))
    for i, sprite in enumerate(images):
        big = sprite.resize((sprite.width * scale, sprite.height * scale), Image.NEAREST)
        img.alpha_composite(big, (i * cell + 4, 4))
        r, g, b, a = big.split()
        tinted = Image.merge("RGBA", (r.point(lambda v: v * 119 // 255), g.point(lambda v: v * 171 // 255),
                                      b.point(lambda v: v * 47 // 255), a))
        img.alpha_composite(tinted, (i * cell + 4, cell + 4))
    img.save(path)


def main() -> int:
    if "--sheet" in sys.argv:
        sheet(sys.argv[sys.argv.index("--sheet") + 1])
        return 0
    check = "--check" in sys.argv
    stale = []
    os.makedirs(OUT, exist_ok=True)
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
