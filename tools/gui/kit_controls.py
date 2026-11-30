"""The inventory's kit controls and work indicators, drawn for the mocks the way the game draws them.

Mirrors ui/client/KitButton.java (a brass stud with a 5 x 5 engraved mark), hud/client/HudGlyph.java (the marks) and
inventory/client/InventoryControls.java (the arrow filling with brass, the parchment veil over a result still being
worked). Keep the masks and colours in step with those files.
"""
from PIL import Image

OUTLINE, BRASS, BRASS_DARK, BRASS_HI = 0x1E120A, 0xB8913E, 0x7A5A22, 0xE8CC80   # hud/client/Bezel.java
INK = 0x3A2A1C
SIZE, SMALL = 11, 7
VEIL = (0xB9, 0xA4, 0x7C, 0xA8)

GLYPHS = {
    "sort": ["#####", ".....", "###..", ".....", "#...."],
    "empty_grid": ["#.#.#", ".....", "#.#.#", "..#..", ".###."],
    "eye": [".....", ".###.", "##.##", ".###.", "....."],
    "eye_shut": [".....", ".....", "#####", ".#.#.", "....."],
}
ARROW = [
    "................",
    ".........##.....",
    ".........###....",
    ".........####...",
    ".........#####..",
    "###############.",
    "################",
    "###############.",
    ".........#####..",
    ".........####...",
    ".........###....",
    ".........##.....",
    "................",
]


def rgba(c, a=255):
    return ((c >> 16) & 255, (c >> 8) & 255, c & 255, a)


def fill(im, x0, y0, x1, y1, c):
    if x1 > x0 and y1 > y0:
        im.alpha_composite(Image.new("RGBA", (x1 - x0, y1 - y0), c), (x0, y0))


def stud(im, x, y, glyph, size=SIZE, lit=False):
    """KitButton.renderWidget."""
    fill(im, x, y, x + size, y + size, rgba(OUTLINE))
    fill(im, x + 1, y + 1, x + size - 1, y + size - 1, rgba(BRASS_HI if lit else BRASS))
    fill(im, x + 1, y + size - 2, x + size - 1, y + size - 1, rgba(BRASS_DARK))
    fill(im, x + size - 2, y + 1, x + size - 1, y + size - 1, rgba(BRASS_DARK))
    gx, gy = x + (size - 5) // 2, y + (size - 5) // 2
    for j, row in enumerate(GLYPHS[glyph]):
        for i, ch in enumerate(row):
            if ch == "#":
                im.putpixel((gx + i, gy + j), rgba(INK))


def work_arrow(im, x, y, progress):
    """InventoryControls.workArrow: the arrow fills with brass from the left."""
    filled = round(16 * progress)
    ink = rgba(BRASS_HI if progress >= 1 else BRASS)
    for j, row in enumerate(ARROW):
        for i in range(filled):
            if row[i] == "#":
                im.putpixel((x + i, y + j), ink)


def veil(im, x, y):
    """InventoryControls.workVeil: the result, faded, while it's worked."""
    fill(im, x, y, x + 16, y + 16, VEIL)
