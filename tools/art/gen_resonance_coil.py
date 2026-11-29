#!/usr/bin/env python3
"""The Resonance Coil's textures (#558 seam 2), drawn by vanilla's rules: 16x16, a few shades per material, light
from the top left. A copper frame round copper windings over a violet Resonance core; the top and bottom are a
copper plate with a violet port.

    python3 -I tools/art/gen_resonance_coil.py
"""
import os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "../../mods/exile-core/src/main/resources/assets/exile_core/textures/block")
COPPER = {"hi": (246, 160, 122), "lt": (231, 124, 86), "md": (193, 90, 54), "dk": (140, 63, 37), "ln": (92, 40, 24)}
VIOLET = {"hi": (226, 190, 255), "lt": (171, 112, 230), "md": (118, 62, 176), "dk": (70, 32, 112)}


def frame(px, x, y):
    """The casing's rim: lit on the top and left edges, shaded on the bottom and right."""
    if x == 0 or y == 0:
        return COPPER["hi"] if (x + y) % 5 else COPPER["lt"]
    if x == 15 or y == 15:
        return COPPER["ln"]
    if x == 1 or y == 1:
        return COPPER["lt"]
    if x == 14 or y == 14:
        return COPPER["dk"]
    return None


def side():
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            c = frame(px, x, y)
            if c is None:
                # violet core in the middle columns, glowing brightest at the centre
                d = abs(x - 7.5)
                core = VIOLET["hi"] if d < 1 else VIOLET["lt"] if d < 2.5 else VIOLET["md"] if d < 4 else VIOLET["dk"]
                c = core
                # copper windings: every other row is wire, lit on its upper edge
                if y % 3 == 2:
                    c = COPPER["md"] if x < 12 else COPPER["dk"]
                elif y % 3 == 0:
                    c = COPPER["lt"] if x < 12 else COPPER["md"]
            px[x, y] = c + (255,)
    return img


def end():
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            c = frame(px, x, y)
            if c is None:
                c = COPPER["md"] if (x * 7 + y * 3) % 11 else COPPER["lt"]
                r = max(abs(x - 7.5), abs(y - 7.5))
                if r < 1.5:
                    c = VIOLET["hi"]
                elif r < 3:
                    c = VIOLET["lt"] if x + y < 16 else VIOLET["md"]
                elif r < 4:
                    c = COPPER["ln"]
            px[x, y] = c + (255,)
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    side().save(os.path.join(OUT, "resonance_coil_side.png"))
    end().save(os.path.join(OUT, "resonance_coil_end.png"))
    print("wrote resonance_coil_side.png and resonance_coil_end.png")


if __name__ == "__main__":
    main()
