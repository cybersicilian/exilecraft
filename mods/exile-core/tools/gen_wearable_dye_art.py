#!/usr/bin/env python3
"""The dye slot's empty icon (docs/dyes.md): python3 mods/exile-core/tools/gen_wearable_dye_art.py

`empty_slot_dye` is a drop outline in vanilla's empty-slot grey. The vial and its liquid are drawn by
tools/textures/layered_drafts.py.
"""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   "src/main/resources/assets/exile_core/textures/item")

SLOT_GREY = (85, 85, 85, 255)

DROP = [
    "................",
    "................",
    ".......a........",
    "......a.a.......",
    "......a.a.......",
    ".....a...a......",
    ".....a...a......",
    "....a.....a.....",
    "....a.....a.....",
    "...a.......a....",
    "...a.a.....a....",
    "...a.a.....a....",
    "...a..a....a....",
    "....a.....a.....",
    ".....aaaaa......",
    "................",
]


def check(art):
    assert len(art) == 16 and all(len(r) == 16 for r in art), "rows must be 16 by 16"


def drop_icon():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(DROP):
        for x, ch in enumerate(row):
            if ch == "a":
                im.putpixel((x, y), SLOT_GREY)
    return im


def main():
    check(DROP)
    os.makedirs(OUT, exist_ok=True)
    drop_icon().save(os.path.join(OUT, "empty_slot_dye.png"))
    print("wrote empty_slot_dye.png")


if __name__ == "__main__":
    main()
