#!/usr/bin/env python3
"""Redwood sign textures for Exile Wilderness. SUPERSEDED (2026-11-29, PR #251): redwood now has its own sign art, so
do not run this; it would overwrite the redwood boards with mangrove copies. Kept for the record.


Redwood wood borrows mangrove's art everywhere: the planks, door and sign items all point at mangrove textures. A
sign's board, though, is drawn from a texture path named after its wood type, and that path has to exist as a real
file: `exile_wilderness:entity/signs/redwood` (the board), `entity/signs/hanging/redwood` (the hanging sign) and
`gui/hanging_signs/redwood` (the hanging-sign edit screen). Amendments also reads the board file to generate its
3D sign models. Without these files, redwood signs render with the missing texture, and Amendments logs "Failed to
generate texture amendments:block/signs/exile_wilderness/sign_redwood". So this writes mangrove's three sign
textures under redwood's names, which keeps the boards matching the planks.

The source is the vanilla 1.21.1 client jar. The launcher keeps it at
~/Library/Application Support/minecraft/versions/1.21.1/1.21.1.jar on macOS:

    python3 tools/textures/redwood_signs.py [path to 1.21.1.jar]
"""
import os
import sys
import zipfile

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "mods", "exile-wilderness", "src", "main", "resources",
                    "assets", "exile_wilderness", "textures")
DEFAULT_JAR = os.path.expanduser("~/Library/Application Support/minecraft/versions/1.21.1/1.21.1.jar")

# vanilla source path -> path under exile_wilderness/textures
FILES = {
    "assets/minecraft/textures/entity/signs/mangrove.png": "entity/signs/redwood.png",
    "assets/minecraft/textures/entity/signs/hanging/mangrove.png": "entity/signs/hanging/redwood.png",
    "assets/minecraft/textures/gui/hanging_signs/mangrove.png": "gui/hanging_signs/redwood.png",
}


def main() -> None:
    jar = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_JAR
    with zipfile.ZipFile(jar) as z:
        for src, dst in FILES.items():
            out = os.path.normpath(os.path.join(ROOT, dst))
            os.makedirs(os.path.dirname(out), exist_ok=True)
            with open(out, "wb") as f:
                f.write(z.read(src))
            print("wrote", os.path.relpath(out))


if __name__ == "__main__":
    main()
