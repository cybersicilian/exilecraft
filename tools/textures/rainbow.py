#!/usr/bin/env python3
"""The rainbow's colours (#1784): one column of hard bands, red outermost (the top row), each band 2 px, its edges fading.

    python3 tools/textures/rainbow.py [--check]
"""
import os, sys
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "../../mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures/environment/rainbow.png")
BANDS = [(214, 74, 60), (232, 138, 54), (240, 214, 88), (104, 190, 92), (74, 148, 214), (84, 96, 196), (140, 92, 186)]


def draw():
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        band = min(6, max(0, (y - 1) // 2))
        alpha = 0 if y in (0, 15) else 130 if y in (1, 14) else 255
        for x in range(16):
            im.putpixel((x, y), BANDS[band] + (alpha,))
    return im


if __name__ == "__main__":
    im = draw()
    if "--check" in sys.argv:
        sys.exit(0 if os.path.exists(OUT) and list(Image.open(OUT).convert("RGBA").getdata()) == list(im.getdata()) else 1)
    im.save(OUT)
