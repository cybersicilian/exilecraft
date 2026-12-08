"""The Geiger counter's dial faces (#2769): its fitted sprite with the needle redrawn at each mark of the reading.

    python3 tools/textures/geiger_dial.py            # write the dial textures
    python3 tools/textures/geiger_dial.py --check    # exit 1 if a written texture differs
    python3 tools/textures/geiger_dial.py --sheet out.png   # the faces side by side at 8x

PLACEHOLDERS: drawn from the shipped geiger_counter.png (fitted by item_drafts.py from the tools sheet) by erasing its
needle and drawing a one-pixel needle from the hub at each mark, in the sprite's own needle shade. A ChatGPT-drafted
dial per docs/sprite-style.md replaces them; the models say so in their "_comment", so missing_art.py lists them.

The marks are the land-contamination lines in exile-rules world/Contamination: 1 (FOOD_LINE: food carries a load),
10 (livestock slow further), 100 (BARREN_LEVEL). The models' overrides read exile_core:reading, the rounded reading in
units of land contamination (GeigerCounterItem.dial).
"""
from __future__ import annotations

import os
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
ITEM = os.path.join(ROOT, "mods/exile-core/src/main/resources/assets/exile_core/textures/item")
SOURCE = os.path.join(ITEM, "geiger_counter.png")
HUB = (5, 10)                 # the dark pivot pixel under the dial
OLD_NEEDLE = [(4, 10), (6, 9), (7, 8)]   # the fitted sprite's needle, erased to the dial's cream
FACE = (238, 223, 184, 255)   # the dial's cream (parchment ramp)
NEEDLE = (94, 74, 50, 255)    # the needle's dark brown, as fitted
# Reading (units of land contamination) -> the needle's pixels out from the hub: at rest it lies flat to the left,
# then up-left, up-right, and pinned to the right. Hand-placed: a ray at 16 px steps in doubled pixels.
MARKS = {
    0: [(4, 10), (3, 10)],
    1: [(4, 9), (4, 8), (3, 7)],
    10: [(6, 9), (6, 8), (7, 7)],
    100: [(6, 9), (7, 9), (8, 9)],
}


def name(mark: int) -> str:
    return f"geiger_counter_dial_{mark}"


def face(src: Image.Image) -> Image.Image:
    """The sprite with its needle erased: what each dial is drawn on."""
    im = src.convert("RGBA").copy()
    for p in OLD_NEEDLE:
        im.putpixel(p, FACE)
    return im


def dial(blank: Image.Image, needle: list[tuple[int, int]]) -> Image.Image:
    """A one-pixel needle over {needle}; every pixel must sit on the cream face, so a refit that moves the dial fails."""
    im = blank.copy()
    for p in needle:
        if blank.getpixel(p) != FACE:
            raise SystemExit(f"needle pixel {p} is off the dial face: was geiger_counter.png refitted?")
        im.putpixel(p, NEEDLE)
    return im


def faces() -> dict[int, Image.Image]:
    blank = face(Image.open(SOURCE))
    return {m: dial(blank, n) for m, n in MARKS.items()}


def main(argv: list[str]) -> int:
    out = faces()
    if "--sheet" in argv:
        path = argv[argv.index("--sheet") + 1]
        sheet = Image.new("RGBA", (16 * len(out) * 8 + 8 * (len(out) - 1), 128), (40, 40, 44, 255))
        for i, im in enumerate(out.values()):
            sheet.paste(im.resize((128, 128), Image.NEAREST), (i * 136, 0))
        sheet.save(path)
        return 0
    bad = 0
    for mark, im in out.items():
        path = os.path.join(ITEM, name(mark) + ".png")
        if "--check" in argv:
            if not os.path.exists(path) or Image.open(path).convert("RGBA").tobytes() != im.tobytes():
                print(f"stale: {os.path.relpath(path, ROOT)}")
                bad = 1
        else:
            im.save(path)
    return bad


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
