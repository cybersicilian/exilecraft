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

# part: (wheel order, media)
PARTS = {
    "tool_handle": (20, ["wood", "bone"]),
    "tool_binding": (21, ["bone"]),
}


with zipfile.ZipFile(JAR) as z:
    for part, (order, media) in PARTS.items():
        path = os.path.join(OUT, f"data/exile_tinkers/exile/knapping/{part}.json")
        with open(path, "w") as f:
            json.dump({"order": order, "result": f"tconstruct:{part}", "media": media, "pattern": rows(z, part)},
                      f, indent=2)
            f.write("\n")
        print(path)
