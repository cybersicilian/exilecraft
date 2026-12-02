#!/usr/bin/env python3
"""The paint pot's art (docs/dyes.md § Paint, #1555): python3 mods/exile-core/tools/gen_paint_art.py

Our own drawing in vanilla's item manner, not a recolour: a squat earthenware pot seen a little from above, its wide
mouth full of paint and one drip run over the front lip, light from the top-left, the clay in the pack's fired clay
ramp (tools/textures/palette.json "fired_clay", copied here). Two layers, as the dye vial has: `paint_liquid` (layer0)
is the paint in the tint greys that the item colour handler multiplies by the paint's colour (the Glow Coat a pale
green-white, the Ghost Coat a see-through pale grey); `paint` (layer1) is the pot over it, clear where the paint shows.
"""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   "src/main/resources/assets/exile_core/textures/item")

CLAY = ["2e2118", "4a2416", "7a3c22", "a8562f", "d0784a", "eea57a"]   # 0 darkest .. 5 highlight
TINT = ["6c6c6c", "8e8e8e", "b2b2b2", "d4d4d4", "f2f2f2"]             # paint greys, multiplied

# Digits are clay shades; letters a-e are paint (tint shade 0-4), clear in the pot layer; '.' is empty.
POT = [
    "................",
    "................",
    "................",
    "....23333332....",
    "...3cccccccc1...",
    "...4eddddddd1...",
    "...45d5555542...",
    "....2c222210....",
    "...34c3333221...",
    "..344b33332210..",
    "..344333332210..",
    "..343333332210..",
    "...2333332210...",
    "....21111100....",
    ".....100000.....",
    "................",
]


def rgb(hex6):
    return tuple(int(hex6[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def check(art):
    assert len(art) == 16 and all(len(r) == 16 for r in art), "rows must be 16 by 16"


def layer(paint):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(POT):
        for x, ch in enumerate(row):
            if paint and "a" <= ch <= "e":
                im.putpixel((x, y), rgb(TINT[ord(ch) - ord("a")]))
            elif not paint and ch.isdigit():
                im.putpixel((x, y), rgb(CLAY[int(ch)]))
    return im


def main():
    check(POT)
    os.makedirs(OUT, exist_ok=True)
    layer(False).save(os.path.join(OUT, "paint.png"))
    layer(True).save(os.path.join(OUT, "paint_liquid.png"))
    print("wrote paint.png, paint_liquid.png")


if __name__ == "__main__":
    main()
