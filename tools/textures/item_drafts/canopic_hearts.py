#!/usr/bin/env python3
"""Stand-in icons for the Canopic Heart in its three states (docs/bosses/27-anu.md, #3099), drawn by rule in the
pack's ramps (docs/sprite-style.md: one object, a closed one-pixel rim in the material's dark shade, light from the
top left) until a ChatGPT sheet is fitted in their place:

- canopic_heart_fragment: a dried scrap of the heart in a twist of tar linen;
- canopic_heart: the heart grown whole, wet, its soul light showing through;
- stilled_canopic_heart: the heart at rest, grey as mummy hide, bound with a band of beaten gold.

Writes mods/exile-frontier/src/main/resources/assets/exile_frontier/textures/item/<name>.png. --check compares.
"""
from __future__ import annotations

import io
import json
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / "mods/exile-frontier/src/main/resources/assets/exile_frontier/textures/item"
RAMPS = json.loads((ROOT / "tools/textures/palette.json").read_text())["ramps"]

# The heart's shape, 16 px: '#' body, 'o' the aorta's stump, '.' empty. Shade is worked out from the shape.
HEART = [
    "................",
    "......oo.oo.....",
    "......oo.oo.....",
    "...###oo#oo##...",
    "..############..",
    ".##############.",
    ".##############.",
    ".##############.",
    ".##############.",
    "..############..",
    "..############..",
    "...##########...",
    "....########....",
    ".....######.....",
    "......####......",
    ".......##.......",
]
SCRAP = [
    "................",
    "................",
    ".......ll.......",
    "......llll......",
    ".....ll##l......",
    "....ll####l.....",
    "....l######l....",
    "...ll#######l...",
    "...l########l...",
    "...l#######ll...",
    "....l######l....",
    "....ll####ll....",
    ".....ll##ll.....",
    "......llll......",
    ".......ll.......",
    "................",
]


def rgb(ramp: str, i: int) -> tuple[int, int, int, int]:
    h = RAMPS[ramp][max(0, min(len(RAMPS[ramp]) - 1, i))]
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


def draw(shape: list[str], inks: dict[str, str], accent=None) -> Image.Image:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))

    def ink(x: int, y: int) -> str:
        return shape[y][x] if 0 <= x < 16 and 0 <= y < 16 else "."

    for y in range(16):
        for x in range(16):
            c = ink(x, y)
            if c == ".":
                continue
            ramp = inks[c]
            edge = any(ink(x + dx, y + dy) == "." for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if edge:
                shade = 0 if (ink(x + 1, y) == "." or ink(x, y + 1) == ".") else 1
            else:
                lit = (15 - x) + (15 - y)          # light from the top left
                shade = 2 + min(3, lit // 6)
                if ink(x - 1, y) != c or ink(x, y - 1) != c:
                    shade = min(shade + 1, len(RAMPS[ramp]) - 2)
            img.putpixel((x, y), rgb(ramp, shade))
    if accent:
        accent(img)
    return img


def band(img: Image.Image) -> None:
    for x in range(16):
        for y in (8, 9):
            if img.getpixel((x, y))[3]:
                img.putpixel((x, y), rgb("beaten_gold", 4 if y == 8 else 2))


def glow(img: Image.Image) -> None:
    for x, y, i in ((6, 6, 4), (7, 7, 5), (8, 8, 4), (7, 9, 3), (9, 6, 3), (8, 10, 3)):
        img.putpixel((x, y), rgb("soul_glow", i))


SPRITES = {
    "canopic_heart_fragment": lambda: draw(SCRAP, {"#": "blood", "l": "tar_linen"}),
    "canopic_heart": lambda: draw(HEART, {"#": "blood", "o": "blood"}, glow),
    "stilled_canopic_heart": lambda: draw(HEART, {"#": "mummy_hide", "o": "mummy_hide"}, band),
}


def main() -> int:
    check = "--check" in sys.argv[1:]
    stale = 0
    for name, make in SPRITES.items():
        buf = io.BytesIO()
        make().save(buf, "PNG")
        path = OUT / f"{name}.png"
        if check:
            same = path.exists() and Image.open(path).tobytes() == Image.open(buf).tobytes()
            stale += not same
            print(f"{path.relative_to(ROOT)}: {'up to date' if same else 'out of date'}")
        else:
            path.write_bytes(buf.getvalue())
            print(f"wrote {path.relative_to(ROOT)}")
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
