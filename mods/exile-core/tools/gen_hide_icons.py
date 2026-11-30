#!/usr/bin/env python3
"""Item icons for the camp's hides: the raw hide and the barked hide (python3 mods/exile-core/tools/gen_hide_icons.py).

Our own drawings in vanilla's item manner (dark outline, light from the top-left, three or four shades a material),
not recolours of vanilla leather. The raw hide is a pegged-out pelt, fur side up, one corner turned to show the pale
flesh side. The barked hide is the hide rolled on the diagonal, its layered end showing at the bottom left, lashed
with two bark strips and dark with tan liquor.
"""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   "src/main/resources/assets/exile_core/textures/item")

PALETTE = {
    ".": None,
    "o": (52, 31, 19),     # outline
    "d": (92, 58, 34),     # fur, shadow
    "m": (122, 80, 47),    # fur
    "l": (150, 104, 64),   # fur, lit
    "h": (178, 132, 86),   # fur, highlight
    "p": (156, 108, 92),   # flesh, shadow
    "f": (201, 154, 132),  # flesh
    "F": (226, 186, 162),  # flesh, lit
    "k": (58, 44, 30),     # bark, dark
    "b": (96, 76, 52),     # bark
    "B": (132, 110, 78),   # bark, lit
    "t": (106, 66, 38),    # tanning hide, shadow
    "u": (140, 90, 52),    # tanning hide
    "U": (170, 116, 70),   # tanning hide, lit
    "w": (204, 156, 110),  # wet sheen
}

RAW_HIDE = [
    "................",
    "..oo........oo..",
    ".ohdo......odmo.",
    ".olhdoooooodmmo.",
    "..ohllllmmmmdo..",
    "..olhlllmmmmdo..",
    ".ollhllmmmmmmdo.",
    ".olllllmmmmmmdo.",
    ".ollllmmmmmmddo.",
    "..olmmmmmmmmdo..",
    "..olmmmmmmmdoo..",
    ".olmmmmmmmdfFpo.",
    ".odmmmmddofFfpo.",
    ".odooooo..opppo.",
    "..o........ooo..",
    "................",
]

BARKED_HIDE = [
    "................",
    "..........oo....",
    ".........oUUo...",
    "........oUUuto..",
    ".......oBUuutto.",
    "......oUBbuttko.",
    ".....oUUubkttoo.",
    "....oUUuuubto...",
    "...oBUuuuttko...",
    "..owBbuuttko....",
    ".owtwbkktto.....",
    ".otwtwttto......",
    "..owtwtto.......",
    "...owtto........",
    "....ooo.........",
    "................",
]


def draw(art, name):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(art):
        assert len(row) == 16, (name, y, row)
        for x, ch in enumerate(row):
            c = PALETTE[ch]
            if c:
                img.putpixel((x, y), (*c, 255))
    img.save(os.path.join(OUT, name + ".png"))


if __name__ == "__main__":
    draw(RAW_HIDE, "raw_hide")
    draw(BARKED_HIDE, "barked_hide")
