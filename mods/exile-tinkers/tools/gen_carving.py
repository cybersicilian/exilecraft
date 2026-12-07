"""Carving patterns: a whittled or carved part is cut to its own item sprite, pixel for pixel (Ian, 2026-11-29).

Reads Tinkers' part sprites (assets/tconstruct/textures/item/tool/parts/<part>.png) and writes each as a 16-row
pattern under data/exile_tinkers/exile/knapping/, where KnapTable reads it as a carved pattern (media wood or bone).
A cell cut on the bench is then the same pixel on the item, and on the tool the part goes into. Deterministic.

Run from the repo root:
  python3 mods/exile-tinkers/tools/gen_carving.py mods/exile-tinkers/src/main/resources [path/to/tconstruct.jar]
"""
import json
import os
import sys
import zipfile

from tinkers_sprites import jar, rows

OUT = sys.argv[1]
JAR = jar(sys.argv[2] if len(sys.argv) > 2 else None)

# result: (sprite, wheel order, media). The gun stock is carved to Tinkers' tough handle sprite, its placeholder art,
# until it has its own (then read that sprite from this mod's textures instead).
PARTS = {
    "tconstruct:tool_handle": ("tool_handle", 20, ["wood", "bone"]),
    "tconstruct:tool_binding": ("tool_binding", 21, ["bone"]),
    "exile_tinkers:gun_stock": ("tough_handle", 22, ["wood", "bone"]),
    # The Part Builder's craftable-material parts, cut by hand instead of in its menu (#2560). They come after the
    # gun stock's forms (23-26) on the wheel; a part a material can't be made of never shows (TinkersParts.canMake).
    "tconstruct:tough_handle": ("tough_handle", 27, ["wood", "bone"]),
    "tconstruct:tough_binding": ("tough_binding", 28, ["bone"]),
    "tconstruct:bow_limb": ("bow_limb", 29, ["wood", "bone"]),
    "tconstruct:bow_grip": ("bow_grip", 30, ["wood", "bone"]),
    "tconstruct:arrow_shaft": ("arrow_shaft", 31, ["wood", "bone"]),
    "tconstruct:repair_kit": ("repair_kit", 32, ["wood", "bone"]),
    "tconstruct:shield_core": ("shield_core", 33, ["wood", "bone"]),
    "exile_tinkers:wand_shaft": ("exile_tinkers:wand_shaft", 34, ["wood", "bone"]),
}


with zipfile.ZipFile(JAR) as z:
    for result, (sprite, order, media) in PARTS.items():
        path = os.path.join(OUT, f"data/exile_tinkers/exile/knapping/{result.split(':')[1]}.json")
        with open(path, "w") as f:
            json.dump({"order": order, "result": result, "media": media, "pattern": rows(z, sprite)},
                      f, indent=2)
            f.write("\n")
        print(path)
