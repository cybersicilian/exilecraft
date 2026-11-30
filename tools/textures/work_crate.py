#!/usr/bin/env python3
"""The Work Crate (docs/station-work.md, #688): our own design, drawn by pixel_style's vanilla rules.

    python3 tools/textures/work_crate.py [--check]

A plank crate in a frame of darker rails, boards running across. Its lid is marked in charcoal: *in* is an arrow
pointing down onto a bar (things go in), *out* an arrow rising off the bar (things come out). The marks are smudged
charcoal, not paint: three dark shades in clumps.

Each design is a 16x16 ASCII stamp; a character names a material and a shade, and faces get clumpy noise.
Writes mods/exile-core/src/main/resources/assets/exile_core/textures/block/work_crate_*.png.
"""
from __future__ import annotations

import io
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pixel_style import Canvas, clumps, stamp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "mods/exile-core/src/main/resources/assets/exile_core/textures/block")

# Shades darkest first: a warm mid wood (between oak and spruce, so it reads as its own crate) and charcoal.
RAMPS = {
    "wood": ["2e2013", "41301c", "574127", "6e5332", "84653d", "9a7849", "b08c58"],
    "char": ["161513", "22201d", "302d29", "3e3a35"],
}

# char -> (material, shade, noisy). Noisy faces vary by one shade around `shade`.
KEY = {
    "W": ("wood", 4, True),   # board face
    "S": ("wood", 6, False),  # lit top or left edge of a board
    "w": ("wood", 3, False),  # board's shadow row
    "F": ("wood", 2, True),   # frame rail
    "f": ("wood", 3, False),  # frame rail's lit edge
    "j": ("wood", 0, False),  # joint
    "K": ("char", 1, True),   # charcoal mark
}

FRAME_TOP = "ffffffffffffffff"
FRAME_BOTTOM = "jjjjjjjjjjjjjjjj"


def board(rows: list[str]) -> list[str]:
    """A board of the inner field (cols 2-13) inside the frame rails (cols 0-1 and 14-15)."""
    return ["fF" + r + "Fj" for r in rows]


SIDE = [FRAME_TOP, "fFFFFFFFFFFFFFFj"] + board([
    "jjjjjjjjjjjj",
    "SSSSSSSSSSSj",
    "SWWWWWWWWWWj",
    "wwwwwwwwwwwj",
    "jjjjjjjjjjjj",
    "SSSSSSSSSSSj",
    "SWWWWWWWWWWj",
    "wwwwwwwwwwwj",
    "jjjjjjjjjjjj",
    "SSSSSSSSSSSj",
    "SWWWWWWWWWWj",
    "wwwwwwwwwwwj",
]) + ["fFFFFFFFFFFFFFFj", FRAME_BOTTOM]

# The lid: three boards running north-south inside the frame; the mark is stamped over them.
LID = [FRAME_TOP, "fFFFFFFFFFFFFFFj"] + board(["SWWwjSWWwjSj" for _ in range(12)]) + ["fFFFFFFFFFFFFFFj", FRAME_BOTTOM]

MARK_IN = [  # an arrow pointing down onto a bar
    "................",
    "................",
    "................",
    ".......KK.......",
    ".......KK.......",
    ".......KK.......",
    ".......KK.......",
    "....KKKKKKKK....",
    ".....KKKKKK.....",
    "......KKKK......",
    ".......KK.......",
    "................",
    "....KKKKKKKK....",
    "................",
    "................",
    "................",
]

MARK_OUT = [  # an arrow rising off the bar
    "................",
    "................",
    "................",
    ".......KK.......",
    "......KKKK......",
    ".....KKKKKK.....",
    "....KKKKKKKK....",
    ".......KK.......",
    ".......KK.......",
    ".......KK.......",
    ".......KK.......",
    ".......KK.......",
    "....KKKKKKKK....",
    "................",
    "................",
    "................",
]


def over(base: list[str], mark: list[str]) -> list[str]:
    return ["".join(m if m != "." else b for b, m in zip(br, mr)) for br, mr in zip(base, mark)]


DESIGNS = {
    "work_crate_side": SIDE,
    "work_crate_bottom": LID,
    "work_crate_top_in": over(LID, MARK_IN),
    "work_crate_top_out": over(LID, MARK_OUT),
}


def draw(name: str, art: list[str]) -> Canvas:
    seed = sum(map(ord, name))
    c = Canvas("wood", 0)
    for i, (ch, mask) in enumerate(sorted(stamp(art).items())):
        mat, shade, noisy = KEY[ch]
        values = clumps(seed + i * 7, [shade - 1, shade, shade + 1], [1, 2, 1]) if noisy else np.full((16, 16), shade)
        c.set(mask, values, mat)
    return c


def render_all() -> dict[str, bytes]:
    out = {}
    for name, art in DESIGNS.items():
        assert len(art) == 16 and all(len(r) == 16 for r in art), f"{name}: art must be 16x16"
        buf = io.BytesIO()
        draw(name, art).render(RAMPS).save(buf, "PNG")
        out[name] = buf.getvalue()
    return out


def main() -> int:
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
