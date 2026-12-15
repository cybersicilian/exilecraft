#!/usr/bin/env python3
"""Tree icons for the formed machines that have no item of their own (docs/sprite-style.md).

    python3 tools/textures/tree_icons.py [--check] [--sheet out.png]

Ian, 2026-12-14, of the stand-in icons four tree nodes wore (stone bricks, a spruce fence gate, iron bars, glass):
"draw the art". A tree node's icon is an item (docs/progression/advancements.md), and a formed machine's id is not
one, so each of these machines gets an emblem item that exists only to be drawn: Exile Core's
`progress/TreeIcons.java` registers the ids in `ICONS` below, in the same order.

Each icon is drawn by hand, pixel by pixel, as 16 rows of 16 characters; a character names a ramp of palette.json
and a shade in it (darkest first). One object, whole; a closed rim in the dark shade of the material it bounds;
light from the top left; a quiet body and one or two bright accents; 16 colours at most.

- stoneworks_yard_emblem: the yard's saw, a steel blade with a brass arbor, biting into a dressed block.
- milking_parlour_emblem: a tin pail brimming with milk on the three-legged milking stool. (The parlour's perk is
  the churn, tools/skills/icons/whole/perk/husbandry/milking_parlour.png; the tree's milk node is vanilla's bucket.)
- abattoir_emblem: a side of meat, ribs showing, hung from a steel hook.
- cloning_vat_emblem: a glass vat between brass caps, a pale curled creature growing in green fluid.

Writes textures/item/<id>.png and models/item/<id>.json under Exile Core's assets. `--check` fails on a stale or
missing file, a sprite over 16 colours or a pure black pixel; `--sheet` lays the four out at 8x and 1x.
"""
from __future__ import annotations

import io
import json
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
N = 16

Legend = dict[str, tuple[str, int]]

STEEL: Legend = {"k": ("steel", 0), "d": ("steel", 2), "s": ("steel", 3), "m": ("steel", 4), "l": ("steel", 5),
                 "h": ("steel", 6)}
BRASS: Legend = {"n": ("brass", 0), "b": ("brass", 2), "B": ("brass", 4), "G": ("brass", 6)}

ICONS: dict[str, tuple[list[str], Legend]] = {
    "stoneworks_yard_emblem": ([
        "......k.kk.k....",
        "...k.klllmkk.k..",
        "...kklhlmmmskk..",
        "..kklhlmmmmssk..",
        ".k.klllnnmmssdkk",
        "..kllmnGBnmsdk..",
        ".kklmmnBbnssdkk.",
        "...kmmmnnssddk.k",
        "OOOOkmmsssddkOOO",
        "OHHHHkksdkkHHHLO",
        "OHLLLLLkkLLLLLMO",
        "OHLLLLLLLLLLLMMO",
        "OHLLLLLLLLLLMMoO",
        "OLLLLLLLMMMMMMoO",
        "OMMMMMMMMoooooOO",
        "OOOOOOOOOOOOOOOO",
    ], {**STEEL, **BRASS,
        "O": ("stone", 0), "o": ("stone", 1), "M": ("stone", 2), "L": ("stone", 3), "H": ("stone", 5)}),
    "milking_parlour_emblem": ([
        "......tttt......",
        "....tt....tt....",
        "...ttttttttttt..",
        "...tWWWWWwwwmt..",
        "...tHWWWwwwmst..",
        "...tBGBBBBBbbt..",
        "....tTHTTSSst...",
        "....tTHTTSSst...",
        ".....tttttttt...",
        ".eeeeeeeeeeeeee.",
        "eDEEEDDDDDDcccce",
        "eDDDDDDDDCCcccce",
        ".eeeeeeeeeeeeee.",
        "..eDe..eCe..ece.",
        ".eDe...eCe...ece",
        ".ee....eee....ee",
    ], {"t": ("tin", 0), "s": ("tin", 1), "S": ("tin", 2), "T": ("tin", 3), "H": ("tin", 5),
        "W": ("bone_white", 5), "w": ("bone_white", 3), "m": ("bone_white", 1),
        "b": ("brass", 2), "B": ("brass", 4), "G": ("brass", 6),
        "e": ("wood", 0), "c": ("wood", 2), "C": ("wood", 3), "D": ("wood", 5), "E": ("wood", 6)}),
    "abattoir_emblem": ([
        ".......kkk......",
        "......kl.mk.....",
        ".......kmk......",
        ".kkkkkkkmkkkkkk.",
        ".kllmmmmmmmmddk.",
        ".kkWkkkkkkkkWkk.",
        "..rWr......rWr..",
        "..rRRr....rRMr..",
        "..rFRRr..rRRMr..",
        "..rFRRRrrRRMMr..",
        "..rFRTmmmmTMMr..",
        "..rRRRmmmmRRMr..",
        "...rRTmmmmTMr...",
        "...rRRTmmTRMr...",
        "....rRRmmRMr....",
        ".....rrrrrr.....",
    ], {**STEEL,
        "r": ("blood", 1), "m": ("blood", 2), "M": ("blood", 3), "R": ("blood", 5),
        "T": ("tallow", 5), "F": ("blood", 6), "W": ("bone_white", 3)}),
    "cloning_vat_emblem": ([
        "....nnnnnnnn....",
        "...nBGBBBBbbn...",
        "..nBGBBBBBbbbn..",
        "..nnnnnnnnnnnn..",
        "...gHvVVVVvvg...",
        "...gHVVPPPVvg...",
        "...gHVPPpPPvg...",
        "...gHVPPPPPvg...",
        "...gHVVPPPVvg...",
        "...gVVPPPVVvg...",
        "...gVVPVPPVvg...",
        "...gVvVVVvvug...",
        "..nnnnnnnnnnnn..",
        "..nBGBBBBBbbbn..",
        ".nBGBBBBBBBbbbn.",
        ".nnnnnnnnnnnnnn.",
    ], {**BRASS,
        "g": ("glass", 0), "H": ("glass", 4),
        "u": ("beryl", 1), "v": ("beryl", 3), "V": ("beryl", 4),
        "P": ("agar", 5), "p": ("agar", 1)}),
}


def _ramps() -> dict[str, list[str]]:
    return json.loads((HERE / "palette.json").read_text())["ramps"]


def draw(name: str) -> Image.Image:
    art, legend = ICONS[name]
    assert len(art) == N and all(len(row) == N for row in art), f"{name}: the art must be 16 rows of 16"
    ramps = _ramps()
    im = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            ramp, shade = legend[ch]
            h = ramps[ramp][shade]
            im.putpixel((x, y), (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255))
    return im


def _png(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def outputs() -> dict[Path, bytes]:
    out: dict[Path, bytes] = {}
    for name in ICONS:
        out[ASSETS / f"textures/item/{name}.png"] = _png(draw(name))
        model = {"parent": "minecraft:item/generated", "textures": {"layer0": f"exile_core:item/{name}"}}
        out[ASSETS / f"models/item/{name}.json"] = (json.dumps(model, indent=2) + "\n").encode()
    return out


def problems() -> list[str]:
    found = []
    for name in ICONS:
        colours = {p for _, p in draw(name).getcolors(256) if p[3]}
        if len(colours) > 16:
            found.append(f"{name}: {len(colours)} colours (16 at most)")
        if any(max(p[:3]) < 24 for p in colours):
            found.append(f"{name}: a pure black pixel (the rim is the material's dark shade)")
    return found


def sheet(path: str, scale: int = 8) -> None:
    pad = 8
    cell = N * scale + pad
    im = Image.new("RGBA", (pad + cell * len(ICONS), pad * 3 + N * scale + N), (40, 36, 34, 255))
    for i, name in enumerate(ICONS):
        icon = draw(name)
        im.alpha_composite(icon.resize((N * scale, N * scale), Image.NEAREST), (pad + i * cell, pad))
        im.alpha_composite(icon, (pad + i * cell, pad * 2 + N * scale))
    im.save(path)


def main() -> int:
    args = sys.argv[1:]
    if "--sheet" in args:
        sheet(args[args.index("--sheet") + 1])
    found = problems()
    stale = [p for p, data in outputs().items() if not p.exists() or p.read_bytes() != data]
    if "--check" in args:
        for p in stale:
            found.append(f"stale or missing: {p.relative_to(ROOT)} (run tools/textures/tree_icons.py)")
    elif not found:
        for p in stale:
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_bytes(outputs()[p])
            print(f"wrote {p.relative_to(ROOT)}")
    print("\n".join(found) or "tree icons: ok")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main())
