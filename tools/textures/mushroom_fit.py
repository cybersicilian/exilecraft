"""Fits the woodland mushrooms' draft (mushroom_drafts/mushroom_draft.png, ChatGPT image generation, prompt beside it; not
repeatable, so it is committed) to 16 px with sprite_fit (docs/sprite-style.md), in the ramps the spore papers use too
(mods/exile-wilderness/tools/gen_mushrooms.py).

    python3 tools/textures/mushroom_fit.py                # rewrite the eleven textures
    python3 tools/textures/mushroom_fit.py --check        # exit 1 if one is stale
    python3 tools/textures/mushroom_fit.py --sheet o.png  # a review sheet only, 1x and 6x on a dark slot
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops

from sprite_fit import cells, fit, keyed, ramp

HERE = Path(__file__).resolve().parent
OUT = HERE.parents[1] / "mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures"
GRID = (4, 3)
RAMPS = {
    "gold": ["5e350d", "7a4a12", "b06e1c", "d99430", "f0b84e", "f9d98a"],
    "mauve": ["3d3a41", "4e4a52", "716c77", "97929c", "bab5bf", "dcd8de"],
    "cream": ["6f6550", "8b8069", "b3a88e", "d3c9b0", "e9e2cf", "f8f4e8"],
    "ink": ["342c2b", "4a423e", "857a6e", "a39787", "bdb2a2", "e0d8ca"],
    "green_white": ["63664c", "878a6c", "afb193", "d0d2b6", "e7e8d4", "f7f8ec"],
    "truffle": ["231523", "503234", "835343", "bc865b", "ecc294", "ffe8c7"],
}
# Texture: the draft's cell in reading order, its ramps. The death cap is the puffball's drawing, a shade greener: both are
# a "White Button" until a spore print tells them apart (#1776), so the draft's own death cap (cells 4 and 10) is not used. The
# ink caps' clump (cell 9) loses its stems at 16 px, so the block is the single cap twice, at two sizes.
CELLS = {
    "item/chanterelle": (0, ["gold"]), "item/oyster": (1, ["mauve"]), "item/puffball": (2, ["cream"]),
    "item/ink_cap": (3, ["ink"]), "item/death_cap": (2, ["green_white"]), "item/truffle": (5, ["truffle"]),
    "block/mushroom/chanterelle": (6, ["gold"]), "block/mushroom/oyster": (7, ["mauve"]),
    "block/mushroom/puffball": (8, ["cream"]), "block/mushroom/ink_cap": (3, ["ink"]),
    "block/mushroom/death_cap": (8, ["green_white"]),
}


def standing(im: Image.Image) -> Image.Image:
    """A block's drawing moved down to stand on the ground."""
    box = im.getbbox()
    out = Image.new("RGBA", im.size)
    out.paste(im.crop(box), (box[0], im.height - (box[3] - box[1])))
    return out


def sprites() -> dict[str, Image.Image]:
    drawn = list(cells(keyed(HERE / "mushroom_drafts/mushroom_draft.png"), *GRID))
    out = {}
    for name, (cell, ramps) in CELLS.items():
        part = drawn[cell]
        if part is None:
            raise SystemExit(f"no drawing for {name}")
        im = fit(part, [ramp(RAMPS[r]) for r in ramps])
        if name == "block/mushroom/ink_cap":
            small = standing(fit(part, [ramp(RAMPS[r]) for r in ramps], size=11))
            im = ImageChops.offset(im, -3, 0)
            im.alpha_composite(small, (6, 5))
        out[name] = standing(im) if name.startswith("block") else im
    return out


def main() -> None:
    imgs = sprites()
    if "--sheet" in sys.argv:
        s = Image.new("RGBA", (6 * 120, 2 * 130), (34, 28, 24, 255))
        for i, im in enumerate(imgs.values()):
            x, y = i % 6 * 120, i // 6 * 130
            s.alpha_composite(im.resize((96, 96), Image.NEAREST), (x + 4, y + 4))
            s.alpha_composite(im, (x + 100, y + 84))
        s.save(sys.argv[sys.argv.index("--sheet") + 1])
        return
    stale = [n for n, im in imgs.items()
             if not np.array_equal(np.array(Image.open(OUT / f"{n}.png").convert("RGBA")), np.array(im))]
    if "--check" in sys.argv:
        sys.exit("stale: " + ", ".join(stale) if stale else 0)
    for n in stale:
        imgs[n].save(OUT / f"{n}.png")
    print(f"{len(stale)} of {len(imgs)} textures written")


if __name__ == "__main__":
    main()
