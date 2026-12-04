#!/usr/bin/env python3
"""The four coloured energy wires' conduit textures (red, blue, green, yellow), our own design on Ender IO's layout.

    python3 tools/textures/wire_conduits.py [--check]

Ender IO draws a conduit from one 64x64 sheet: the tube's side is the 16x52 strip at (0, 0) and the end plate where it
meets a block is the 24x24 square at (40, 40); the rest of the sheet is unused. The design is an insulated cable: a
dark rubber sheath, the colour's insulation with a spiral wrap, lit from the top-left as vanilla does; the end plate is
a riveted brass socket ringed in the wire's colour. Shades follow pixel_style's rules (a handful per material, no
gradients, no dithering). Writes mods/exile-core/src/main/resources/assets/exile_core/textures/block/conduit/<c>_wire.png.
"""
import io
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "mods/exile-core/src/main/resources/assets/exile_core/textures/block/conduit")

# Five shades per material, darkest first.
RAMPS = {
    "red": ["4a0f0f", "7a1a17", "a8281f", "cf3f2c", "e86a4f"],
    "blue": ["0f1f4a", "1a3378", "244ca8", "3a6fd0", "6a9ae8"],
    "green": ["10380f", "1d5e1a", "2c8424", "45a83a", "76cc62"],
    "yellow": ["4a3a08", "7d620f", "b08c16", "d9b32a", "f0d65c"],
}
SHEATH = ["141416", "232326", "323236", "45454a", "5a5a60"]
BRASS = ["3e2b10", "6e5020", "9c742c", "c39a46", "e0c072"]

# The tube's cross-section across the strip's 16 columns: (material, shade). Light comes from the left.
PROFILE = [("s", 0), ("s", 3), ("s", 2), ("s", 1), ("c", 4), ("c", 3), ("c", 3), ("c", 2),
           ("c", 2), ("c", 2), ("c", 1), ("c", 1), ("s", 2), ("s", 2), ("s", 1), ("s", 0)]
WRAP = 6  # rows per turn of the spiral wrap


def rgb(h: str) -> tuple[int, int, int, int]:
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255


def draw(colour: str) -> Image.Image:
    core = RAMPS[colour]
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    px = im.load()
    for y in range(52):
        for x, (mat, shade) in enumerate(PROFILE):
            if mat == "c":
                # the wrap: a 1 px band that climbs one column per row, lighter on the lit side, a shadow under it
                band = (x - 4 + y) % WRAP
                if band == 0:
                    shade = min(4, shade + 1)
                elif band == 1:
                    shade = max(0, shade - 1)
            px[x, y] = rgb((core if mat == "c" else SHEATH)[shade])
    # end plate: brass square, coloured ring, dark socket, three copper pins, corner rivets
    for y in range(24):
        for x in range(24):
            edge = min(x, y, 23 - x, 23 - y)
            if edge == 0:
                h = BRASS[0]
            elif edge == 1:
                h = BRASS[4] if (x == 1 or y == 1) else BRASS[1]
            elif edge <= 3:
                h = BRASS[3] if x < y else BRASS[2]
            elif edge <= 5:
                h = core[3] if (edge == 4 and (x == 4 or y == 4)) else core[2] if edge == 4 else core[1]
            elif edge == 6:
                h = SHEATH[1]
            else:
                h = SHEATH[0]
            px[40 + x, 40 + y] = rgb(h)
    for cx, cy in ((3, 3), (20, 3), (3, 20), (20, 20)):
        px[40 + cx, 40 + cy] = rgb(BRASS[4])
        px[40 + cx + 1, 40 + cy + 1] = rgb(BRASS[0])
    for cx, cy in ((9, 10), (14, 10), (11, 14)):
        px[40 + cx, 40 + cy] = rgb(BRASS[4])
        px[40 + cx + 1, 40 + cy] = rgb(BRASS[2])
        px[40 + cx, 40 + cy + 1] = rgb(BRASS[2])
        px[40 + cx + 1, 40 + cy + 1] = rgb(BRASS[1])
    return im


def png(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def main(argv: list[str]) -> int:
    stale = []
    os.makedirs(OUT, exist_ok=True)
    for colour in RAMPS:
        path = os.path.join(OUT, f"{colour}_wire.png")
        data = png(draw(colour))
        old = open(path, "rb").read() if os.path.exists(path) else None
        if old != data:
            if "--check" in argv:
                stale.append(path)
            else:
                open(path, "wb").write(data)
    for path in stale:
        print("stale:", os.path.relpath(path, ROOT))
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
