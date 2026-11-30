#!/usr/bin/env python3
"""Ammo stores and turrets (docs/ammo-and-turrets.md): our own designs, drawn by pixel_style's vanilla rules.

    python3 tools/textures/ammo_and_turrets.py [--check]

- Arrow rack: a frame of dark boards; arrows stand in it, fletching up, heads in the lower slot board.
- Ammo crate: an olive-painted plank crate with iron corner brackets and three stencilled cartridges.
- Munitions rack: an iron frame with two shelves of shells lying side-on (steel body, red band, brass nose).
- Arrow turret: board housing with an iron-banded arrow slit; on top, a crossbow seen from above.
- Fire control: an iron casing with a range dial and a lamp (lit while it fires the cannon); on top, a sight.
- Coin turret: a riveted iron drum with a brass muzzle; on top, a brass coin slot over the feed (#505).

Each design is a 16x16 ASCII stamp; a character names a material and a shade, and faces get clumpy noise.
Writes mods/exile-core/src/main/resources/assets/exile_core/textures/block/<name>.png.
"""
from __future__ import annotations

import io
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pixel_style import Canvas, clumps, stamp  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "mods/exile-core/src/main/resources/assets/exile_core/textures/block")

# Shades darkest first.
RAMPS = {
    "wood": ["2a1b10", "3b2716", "4f351e", "634428", "765332", "8a633d", "9e7548"],
    "olive": ["1f2412", "2c3319", "3a4321", "48532a", "566334", "66743f", "7a8a50"],
    "iron": ["2b2d31", "3e4146", "55595f", "6c7178", "868b92", "a2a7ad", "c4c8cc"],
    "feather": ["6e6a63", "938e85", "b9b3a8", "d8d2c6", "eeeae1"],
    "brass": ["4a3510", "70521c", "987329", "be963c", "dcbb62"],
    "paint": ["8a8460", "b2ab7c", "d6cf9c"],
    "red": ["4a1010", "741c18", "9c2a20", "c0402c"],
    "lamp": ["3a1410", "5a1d16", "7a2a1e", "ff5a3a", "ffb08a"],
    "glass": ["1a2a30", "2c4650", "4a6e78", "7aa4ac"],
}

# char -> (material, shade, noisy). Noisy faces vary by one shade around `shade`.
KEY = {
    "W": ("wood", 4, True), "w": ("wood", 2, False), "j": ("wood", 0, False), "D": ("wood", 1, False),
    "S": ("wood", 6, False), "s": ("wood", 3, False),
    "O": ("olive", 4, True), "o": ("olive", 2, False), "J": ("olive", 0, False),
    "I": ("iron", 4, True), "i": ("iron", 2, False), "k": ("iron", 0, False), "L": ("iron", 6, False),
    "F": ("feather", 4, False), "f": ("feather", 2, False),
    "H": ("iron", 5, False), "h": ("iron", 3, False),
    "B": ("brass", 4, False), "b": ("brass", 2, False),
    "P": ("paint", 2, False), "p": ("paint", 0, False),
    "R": ("red", 3, False), "r": ("red", 1, False),
    "G": ("glass", 3, False), "g": ("glass", 1, False),
    "1": ("lamp", 1, False), "2": ("lamp", 2, False), "3": ("lamp", 3, False), "4": ("lamp", 4, False),
}

DESIGNS = {
    "arrow_rack_side": [
        "WWWWWWWWWWWWWWWW",
        "wwwwwwwwwwwwwwww",
        "WDFfDDFfDDFfDFfW",
        "WDFfDDFfDDFfDFfW",
        "WDffDDffDDffDffW",
        "WDSDDDSDDDSDDSDW",
        "WDSDDDSDDDSDDSDW",
        "WDSDDDSDDDSDDSDW",
        "WDSDDDSDDDSDDSDW",
        "WDSDDDSDDDSDDSDW",
        "WDSDDDSDDDSDDSDW",
        "WWWWWWWWWWWWWWWW",
        "wwwwwwwwwwwwwwww",
        "WDHDDDHDDDHDDHDW",
        "WDhDDDhDDDhDDhDW",
        "jjjjjjjjjjjjjjjj",
    ],
    "arrow_rack_top": [
        "WWWWWWWWWWWWWWWW",
        "WwwwwwwwwwwwwwwW",
        "WwDDDDDDDDDDDDwW",
        "WwDFfDDFfDDFfDwW",
        "WwDfSDDfSDDfSDwW",
        "WwDDDDDDDDDDDDwW",
        "WwDDFfDDFfDDFfwW",
        "WwDDfSDDfSDDfSwW",
        "WwDDDDDDDDDDDDwW",
        "WwDFfDDFfDDFfDwW",
        "WwDfSDDfSDDfSDwW",
        "WwDDDDDDDDDDDDwW",
        "WwDDFfDDFfDDFfwW",
        "WwDDfSDDfSDDfSwW",
        "WwwwwwwwwwwwwwwW",
        "jjjjjjjjjjjjjjjj",
    ],
    "ammo_crate_side": [
        "LIIOOOOOOOOOOIIL",
        "IiOOOOOOOOOOOOii",
        "IOOOOOOOOOOOOOOi",
        "OOOOOOOOOOOOOOOO",
        "oooooooooooooooo",
        "JJJJJJJJJJJJJJJJ",
        "OOOOOPOOPOOPOOOO",
        "OOOOPPpPPpPPpOOO",
        "OOOOPPpPPpPPpOOO",
        "OOOOPPpPPpPPpOOO",
        "oooopppppppppooo",
        "JJJJJJJJJJJJJJJJ",
        "OOOOOOOOOOOOOOOO",
        "IOOOOOOOOOOOOOOi",
        "IiOOOOOOOOOOOOii",
        "kiikkkkkkkkkkiik",
    ],
    "ammo_crate_top": [
        "LIIIIIIIIIIIIIIk",
        "IOOOOOOOOOOOOOOi",
        "IOOOOOOOOOOOOOOi",
        "IOOOOOOOOOOOOOOi",
        "IoooooooooooooOi",
        "IJJJJJJJJJJJJJJi",
        "IOOOOOOOOOOOOOOi",
        "IOOOOOOOOOOOOOOi",
        "IOOOOOOOOOOOOOOi",
        "IoooooooooooooOi",
        "IJJJJJJJJJJJJJJi",
        "IOOOOOOOOOOOOOOi",
        "IOOOOOOOOOOOOOOi",
        "IOOOOOOOOOOOOOOi",
        "IoooooooooooooOi",
        "kiiiiiiiiiiiiiik",
    ],
    "munitions_rack_side": [
        "LLLLLLLLLLLLLLLL",
        "IiiiiiiiiiiiiiiI",
        "IkkkkkkkkkkkkkkI",
        "IkHHHHHRRHHBBbkI",
        "IkHHHHHRRHHBBBbI",
        "IkhhhhhrrhhbbbkI",
        "IkkkkkkkkkkkkkkI",
        "IIIIIIIIIIIIIIII",
        "iiiiiiiiiiiiiiii",
        "IkkkkkkkkkkkkkkI",
        "IkHHHHHRRHHBBbkI",
        "IkHHHHHRRHHBBBbI",
        "IkhhhhhrrhhbbbkI",
        "IkkkkkkkkkkkkkkI",
        "IIIIIIIIIIIIIIII",
        "kkkkkkkkkkkkkkkk",
    ],
    "munitions_rack_top": [
        "LIIIIIIIIIIIIIIk",
        "IHiIIIIIIIIIIHii",
        "IiIIIIIIIIIIIiIi",
        "IIIIIIIIIIIIIIIi",
        "IIIIkkkkkkkkIIIi",
        "IIIIkBBbbBBkIIIi",
        "IIIIkBbbbbBkIIIi",
        "IIIIkbbkkbbkIIIi",
        "IIIIkbbkkbbkIIIi",
        "IIIIkBbbbbBkIIIi",
        "IIIIkBBbbBBkIIIi",
        "IIIIkkkkkkkkIIIi",
        "IIIIIIIIIIIIIIIi",
        "IHiIIIIIIIIIIHii",
        "IiIIIIIIIIIIIiIi",
        "kiiiiiiiiiiiiiik",
    ],
    "arrow_turret_side": [
        "WWWWWWWWWWWWWWWW",
        "wwwwwwwwwwwwwwww",
        "WWWWWWLIIkWWWWWW",
        "WWWWWWIjjiWWWWWW",
        "jjjjjjIjjijjjjjj",
        "WWWWWWLIIkWWWWWW",
        "WWWWWWIjjiWWWWWW",
        "WWWWWWIjjiWWWWWW",
        "jjjjjjIjjijjjjjj",
        "WWWWWWIjjiWWWWWW",
        "WWWWWWLIIkWWWWWW",
        "WWWWWWWWWWWWWWWW",
        "jjjjjjjjjjjjjjjj",
        "WWWWWWWWWWWWWWWW",
        "wwwwwwwwwwwwwwww",
        "jjjjjjjjjjjjjjjj",
    ],
    "arrow_turret_top": [
        "WWWWWWWWWWWWWWWW",
        "WWWWWWWHhWWWWWWW",
        "WWWWWWWSsWWWWWWW",
        "WkWWWWWSsWWWWWkW",
        "WIkWWWWSsWWWWkIW",
        "WWIkfffSsfffkIWW",
        "WWWIIIIssIIIIWWW",
        "jjjjjjjssjjjjjjj",
        "WWWWWWWssWWWWWWW",
        "WWWWWWWssWWWWWWW",
        "WWWWWWiIIiWWWWWW",
        "WWWWWWWssWWWWWWW",
        "jjjjjjjssjjjjjjj",
        "WWWWWWWssWWWWWWW",
        "WWWWWWWwwWWWWWWW",
        "jjjjjjjjjjjjjjjj",
    ],
    "fire_control_side": [
        "LLLLLLLLLLLLLLLL",
        "LIIIIIIIIIIIIIIi",
        "LIkkkkkkIIIIIIIi",
        "LIkGGGGkII122Iii",
        "LIkGgHGkII1221Ii",
        "LIkGHgGkII2222Ii",
        "LIkGGGgkIIi22iIi",
        "LIkkkkkkIIIIIIIi",
        "LIIIIIIIIIIIIIIi",
        "kkkkkkkkkkkkkkkk",
        "LIIIIIIIIIIIIIIi",
        "LIkHkHkHkHkHkHIi",
        "LIIIIIIIIIIIIIIi",
        "LIkHkHkHkHkHkHIi",
        "LIIIIIIIIIIIIIIi",
        "kiiiiiiiiiiiiiik",
    ],
    "fire_control_top": [
        "LIIIIIIIIIIIIIIk",
        "IHiIIIIkIIIIIHii",
        "IiIIIIIkIIIIIiIi",
        "IIIIIIIkIIIIIIIi",
        "IIIIIkkkkkIIIIIi",
        "IIIIkGGkGGkIIIIi",
        "IIIIkGgkgGkIIIIi",
        "IkkkkkkRkkkkkkki",
        "IIIIkGgkgGkIIIIi",
        "IIIIkGGkGGkIIIIi",
        "IIIIIkkkkkIIIIIi",
        "IIIIIIIkIIIIIIIi",
        "IIIIIIIkIIIIIIIi",
        "IHiIIIIkIIIIIHii",
        "IiIIIIIkIIIIIiIi",
        "kiiiiiiiiiiiiiik",
    ],
    "coin_turret_side": [
        "kkkkkkkkkkkkkkkk",
        "LIIIIIIIIIIIIIIi",
        "LIHIIIIIIIIIIHIi",
        "LIIIIIbbbbIIIIIi",
        "LIIIIbBBBBbIIIIi",
        "LIIIbBbkkbBbIIIi",
        "LIIIbBkkkkBbIIIi",
        "LIIIbBkkkkBbIIIi",
        "LIIIbBbkkbBbIIIi",
        "LIIIIbBBBBbIIIIi",
        "LIIIIIbbbbIIIIIi",
        "LIHIIIIIIIIIIHIi",
        "LIIIIIIIIIIIIIIi",
        "kkkkkkkkkkkkkkkk",
        "LIkHkHkHkHkHkHIi",
        "kiiiiiiiiiiiiiik",
    ],
    "coin_turret_top": [
        "LIIIIIIIIIIIIIIk",
        "IHiIIIIIIIIIIHii",
        "IiIIIIIIIIIIIiIi",
        "IIIIIIIIIIIIIIIi",
        "IIIIIbbbbbbIIIIi",
        "IIIIbBBBBBBbIIIi",
        "IIIIbBkkkkBbIIIi",
        "IIIIbBkkkkBbIIIi",
        "IIIIbBkkkkBbIIIi",
        "IIIIbBkkkkBbIIIi",
        "IIIIbBBBBBBbIIIi",
        "IIIIIbbbbbbIIIIi",
        "IIIIIIIIIIIIIIIi",
        "IHiIIIIIIIIIIHii",
        "IiIIIIIIIIIIIiIi",
        "kiiiiiiiiiiiiiik",
    ],
}


def lit(art: list[str]) -> list[str]:
    """Fire control's side with its lamp lit: lamp shades 1-2 become 3-4."""
    return [row.replace("1", "3").replace("2", "4") for row in art]


DESIGNS["fire_control_side_on"] = lit(DESIGNS["fire_control_side"])


def draw(name: str, art: list[str]) -> Canvas:
    seed = sum(map(ord, name))
    c = Canvas("wood", 0)
    masks = stamp(art)
    for i, (ch, mask) in enumerate(sorted(masks.items())):
        mat, shade, noisy = KEY[ch]
        values = clumps(seed + i * 7, [shade - 1, shade, shade + 1], [1, 2, 1]) if noisy else np.full((16, 16), shade)
        c.set(mask, values, mat)
    return c


def render_all() -> dict[str, bytes]:
    out = {}
    for name, art in DESIGNS.items():
        assert len(art) == 16 and all(len(r) == 16 for r in art), f"{name}: art must be 16x16"
        buf = io.BytesIO()
        draw(name, art).render(RAMPS).save(buf, "PNG")
        out[name] = buf.getvalue()
    return out


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    for name, data in render_all().items():
        path = os.path.join(OUT, name + ".png")
        if check:
            if not os.path.exists(path) or open(path, "rb").read() != data:
                stale.append(name)
            continue
        with open(path, "wb") as f:
            f.write(data)
    if stale:
        print("stale:", ", ".join(stale))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
