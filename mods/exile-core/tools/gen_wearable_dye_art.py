#!/usr/bin/env python3
"""The wearable dye's art (docs/dyes.md): the vial and its liquid, and the dye slot's empty icon
(python3 mods/exile-core/tools/gen_wearable_dye_art.py).

Our own drawings in vanilla's item manner, not a recolour of the glass bottle: a small teardrop vial (a drop of dye)
under a wide cork, light from the top-left, the glass and cork in the pack's ramps (tools/textures/palette.json
"glass" and "wood", copied here). Two layers, as the brews have: `wearable_dye_liquid` (layer0) is the liquid in the
tint greys the item colour handler multiplies by the dye's first colour; `wearable_dye` (layer1) is the glass and
cork over it, clear where the liquid shows. `empty_slot_dye` is a drop outline in vanilla's empty-slot grey.
"""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   "src/main/resources/assets/exile_core/textures/item")

GLASS = ["2d4a52", "4b7480", "75a3ad", "a7cdd3", "d3ecee", "f2fbfb"]          # 0 darkest .. 5 glint
WOOD = ["2e2016", "45301f", "5e432b", "7a5a3a", "96734b", "b18e60", "c9a877"]  # A .. G
TINT = ["7c7c7c", "9c9c9c", "bcbcbc", "dadada", "f4f4f4"]                      # liquid greys, multiplied
SLOT_GREY = (85, 85, 85, 255)

# Digits are glass shades, letters cork, '~' the inside (clear in the glass layer, the liquid's place).
VIAL = [
    "................",
    "......AAAA......",
    ".....AGFEDA.....",
    ".....ADDCBA.....",
    "......4~~1......",
    "......4~~1......",
    ".....3~~~~1.....",
    "....3~5~~~~1....",
    "...3~5~~~~~~1...",
    "...3~5~~~~~~1...",
    "...2~~~~~~~~1...",
    "...2~~~~~~~~0...",
    "....2~~~~~~0....",
    ".....1~~~~0.....",
    "......1000......",
    "................",
]
# The liquid fills the vial from this row down; the neck above stays clear glass.
LIQUID_TOP = 6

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


def rgb(hex6):
    return tuple(int(hex6[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def check(art):
    assert len(art) == 16 and all(len(r) == 16 for r in art), "rows must be 16 by 16"


def glass_layer():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(VIAL):
        for x, ch in enumerate(row):
            if ch.isdigit():
                im.putpixel((x, y), rgb(GLASS[int(ch)]))
            elif "A" <= ch <= "G":
                im.putpixel((x, y), rgb(WOOD[ord(ch) - ord("A")]))
    return im


def liquid_layer():
    """The inside from LIQUID_TOP down: a bright surface row, lit left, dark right and bottom (the brews' rule)."""
    inside = {(x, y) for y, row in enumerate(VIAL) for x, ch in enumerate(row) if ch in "~5" and y >= LIQUID_TOP}
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for (x, y) in inside:
        up, down, left, right = (x, y - 1) in inside, (x, y + 1) in inside, (x - 1, y) in inside, (x + 1, y) in inside
        if not up:
            shade = 4
        elif not down and not right:
            shade = 1
        elif not right or not down:
            shade = 2
        else:
            shade = 3
        im.putpixel((x, y), rgb(TINT[shade]))
    return im


def drop_icon():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(DROP):
        for x, ch in enumerate(row):
            if ch == "a":
                im.putpixel((x, y), SLOT_GREY)
    return im


def main():
    check(VIAL)
    check(DROP)
    os.makedirs(OUT, exist_ok=True)
    glass_layer().save(os.path.join(OUT, "wearable_dye.png"))
    liquid_layer().save(os.path.join(OUT, "wearable_dye_liquid.png"))
    drop_icon().save(os.path.join(OUT, "empty_slot_dye.png"))
    print("wrote wearable_dye.png, wearable_dye_liquid.png, empty_slot_dye.png")


if __name__ == "__main__":
    main()
