"""Draw woodland caps and fit their item icons to the spore paper ramps.
The item drafts and prompts live in mushroom_drafts/ (#1776).

    python3 tools/textures/mushroom_fit.py                # rewrite the eleven textures
    python3 tools/textures/mushroom_fit.py --check        # exit 1 if one is stale
    python3 tools/textures/mushroom_fit.py --sheet o.png  # a review sheet only, 1x and 6x on a dark slot
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

from sprite_kit import ascii_canvas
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
# Inventory icons use the original draft. The two White Buttons deliberately
# share a silhouette and differ only by the spore-paper ramps (#1776).
CELLS = {
    "item/chanterelle": (0, ["gold"]), "item/oyster": (1, ["mauve"]), "item/puffball": (2, ["cream"]),
    "item/ink_cap": (3, ["ink"]), "item/death_cap": (2, ["green_white"]), "item/truffle": (5, ["truffle"]),
}
BUTTON = """
.....554
....55443
...5444432..54
...4434321.5443
....33221..3321
.....32.....21
"""
CAPS = {
    "puffball": ("cream", BUTTON),
    "death_cap": ("green_white", BUTTON),
    "chanterelle": ("gold", """
    ....54....45
    ....34555443
    .....243332
    ......342...54
    ..54..23..4543
    .43454.3..232
    ..232..31.32
    ...22..21.2
    ...21..21.1
    """),
    "ink_cap": ("ink", """
    .....54
    ....5443
    ....4432
    ....4322
    ....3212..54
    ...12101.5432
    ...0.4...4321
    .....4...1010
    .....3....4
    .....3....3
    .....2....2
    """),
    "oyster": ("mauve", """
    ......55444
    .....5433322
    ......23432
    ...544433..54
    ..544322.45443
    ...3333214332
    .....232233
    ......2112
    """),
}


def sprites() -> dict[str, Image.Image]:
    drawn = list(cells(keyed(HERE / "mushroom_drafts/mushroom_draft.png"), *GRID))
    out = {}
    for name, (cell, ramps) in CELLS.items():
        part = drawn[cell]
        if part is None:
            raise SystemExit(f"no drawing for {name}")
        out[name] = fit(part, [ramp(RAMPS[r]) for r in ramps])
    for species, (material, pattern) in CAPS.items():
        rows = pattern.split()
        art = ["." * 16] * (16 - len(rows)) + [row.ljust(16, ".") for row in rows]
        legend = {str(i): (material, i) for i in range(len(RAMPS[material]))}
        out[f"block/mushroom/{species}"] = ascii_canvas(art, legend).render(RAMPS)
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
