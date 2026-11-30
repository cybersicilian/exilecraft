#!/usr/bin/env python3
"""The hunt trophy banner pattern (#299): a bull-horned beast's skull over two crossed spears, their heads in the top
corners. Our own design, drawn the way vanilla draws banner charges.

    python3 tools/textures/hunt_trophy_pattern.py

Writes Exile Core's `textures/entity/banner/hunt_trophy.png` and `textures/entity/shield/hunt_trophy.png`.

How vanilla draws a charge (read from 1.21.1's `banner/skull.png`): a 64x64 mask whose pixels are near-white and
whose alpha does the shading, so the dye colour stays true. The banner's front face is the 20x40 block at (1, 1);
the same design repeats on the back face at (22, 1). A shield's face is 12x22 at (1, 1). Light comes from the top
left: each part's top and left edge is a step brighter, its bottom and right edge a step darker.
"""
import os

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "mods", "exile-core", "src", "main", "resources",
                    "assets", "exile_core", "textures", "entity")

# Tones as (grey, alpha): vanilla's charges sit between 225 and 255 grey, with alpha for the shade.
TONES = [(196, 205), (214, 228), (232, 246), (246, 255), (255, 255)]
BLADE, SHAFT, BINDING, BONE, HORN = 3, 2, 1, 3, 2

# The banner face, 20 wide and 40 tall. Each part is a mask; later parts are drawn over earlier ones.
SKULL = [  # 10 wide, placed at column 5, row 10
    "..######..",
    ".########.",
    "##########",
    "##########",
    "#..####..#",
    "#..####..#",
    "##########",
    ".########.",
    "..######..",
    "..##..##..",
    "..######..",
    "..#.##.#..",
    "...####...",
    "....##....",
]
HORNS = [  # full width, from row 5: they rise from the skull, clear of the spear shafts
    "......#......#......",
    ".....##......##.....",
    ".....#........#.....",
    ".....##......##.....",
    "......##....##......",
]


def mask_from(rows, left, top, width, height):
    m = [[False] * width for _ in range(height)]
    for r, line in enumerate(rows):
        for c, ch in enumerate(line):
            if ch == "#" and 0 <= top + r < height and 0 <= left + c < width:
                m[top + r][left + c] = True
    return m


def spear(width, height, flip):
    """A spear from the top corner to the opposite bottom: a leaf blade, a binding, then the shaft."""
    blade = [[False] * width for _ in range(height)]
    binding = [[False] * width for _ in range(height)]
    shaft = [[False] * width for _ in range(height)]
    col = (lambda c: width - 1 - c) if flip else (lambda c: c)
    for r, cs in {0: [0], 1: [0, 1], 2: [0, 1, 2], 3: [1, 2]}.items():
        for c in cs:
            blade[r][col(c)] = True
    binding[4][col(2)] = True
    for r in range(5, 37):
        shaft[r][col(2 + (r - 5) // 2)] = True
    binding[37][col(18)] = True
    return [(blade, BLADE), (binding, BINDING), (shaft, SHAFT)]


def shade(layers, width, height):
    """Composite masks into tone indices: each part bevelled against its own outline."""
    out = [[None] * width for _ in range(height)]
    for mask, base in layers:
        for y in range(height):
            for x in range(width):
                if not mask[y][x]:
                    continue
                inside = lambda dx, dy: 0 <= x + dx < width and 0 <= y + dy < height and mask[y + dy][x + dx]
                t = base
                if not inside(0, -1) or not inside(-1, 0):
                    t = min(t + 1, len(TONES) - 1)
                elif not inside(0, 1) or not inside(1, 0):
                    t = max(t - 1, 0)
                out[y][x] = t
    return out


def paint(image, design, ox, oy):
    for y, row in enumerate(design):
        for x, t in enumerate(row):
            if t is not None:
                g, a = TONES[t]
                image.putpixel((ox + x, oy + y), (g, g, g, a))


def banner():
    w, h = 20, 40
    layers = spear(w, h, False) + spear(w, h, True)
    layers += [(mask_from(HORNS, 0, 5, w, h), HORN), (mask_from(SKULL, 5, 10, w, h), BONE)]
    design = shade(layers, w, h)
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    paint(im, design, 1, 1)   # front face
    paint(im, design, 22, 1)  # back face, as vanilla's charges repeat it
    return im


def shield():
    w, h = 12, 22
    horns = ["..#......#..", ".##......##.", ".#........#.", ".##......##.", "..##....##.."]
    design = shade([(mask_from(horns, 0, 1, w, h), HORN), (mask_from(SKULL, 1, 5, w, h), BONE)], w, h)
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    paint(im, design, 1, 1)
    return im


def main():
    for kind, im in (("banner", banner()), ("shield", shield())):
        out = os.path.join(ROOT, kind)
        os.makedirs(out, exist_ok=True)
        im.save(os.path.join(out, "hunt_trophy.png"))
        print("wrote", os.path.join(out, "hunt_trophy.png"))


if __name__ == "__main__":
    main()
