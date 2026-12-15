"""Writes the bodies, the look kit (sleepers.py: species palettes and the parts a look is built from), the clothes
(clothes.py), how townsfolk and specialists look and dress (folk.py), and a review sheet.

    python3 tools/skins/build.py                  # write everything
    python3 tools/skins/build.py --sheet out.png  # also a contact sheet of sample townsfolk (folk_sheet.py)
    python3 tools/skins/build.py --species out.png  # also every species in its own body
    python3 tools/skins/build.py --check          # exit 1 if any output is stale

Deterministic: every layer has a fixed seed. A PNG is stale when its pixels differ, not its bytes: zlib packs the
same picture differently from one machine to the next (#3457). Female townsfolk use the slim (Alex) build, so each outfit is drawn
twice: `<name>.png` for wide arms and `<name>_slim.png` for slim.
"""
from __future__ import annotations

import argparse
import io
import sys
from pathlib import Path

from PIL import Image

from bake import COMMONS, CORE, FRONTIER, LEGENDS, ROOT, SEXES, body_image, png
from clothes import clothes
from folk import WIKI_FACES, folk
from folk_sheet import faces, review, species_sheet
from garments import IRISES, SKIN_TONES
from sleepers import sleeper_kit

# folders that hold only what this writes: anything else in them is removed
OWNED = [CORE / d for d in ("textures/entity/sleeper", "textures/entity/clothes", "textures/item/clothes", "models/item/clothes")]
OWNED += [mod / "textures/entity/folk" for mod in (COMMONS, LEGENDS, FRONTIER)] + [WIKI_FACES]


def outputs() -> dict[Path, bytes]:
    bodies = {COMMONS / f"textures/entity/folk/body/{tone}_{eyes}_{sex}.png": png(body_image(tone, eyes, sex == "female"))
              for tone in SKIN_TONES for eyes in IRISES for sex in SEXES}
    files = {**bodies, **sleeper_kit(), **clothes(), **folk()}
    return {**files, **faces(files)}


def same(path: Path, data: bytes) -> bool:
    """Whether the file on disk already holds this output: the same bytes, or for a PNG the same picture."""
    if not path.exists():
        return False
    old = path.read_bytes()
    if old == data:
        return True
    if path.suffix != ".png":
        return False
    try:
        a, b = Image.open(io.BytesIO(old)), Image.open(io.BytesIO(data))
        return a.size == b.size and a.convert("RGBA").tobytes() == b.convert("RGBA").tobytes()
    except OSError:
        return False


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--sheet", type=Path)
    ap.add_argument("--species", type=Path)
    a = ap.parse_args()
    files = outputs()
    stale = [p for p, b in files.items() if not same(p, b)]
    stray = [p for d in OWNED for p in d.rglob("*.*") if p not in files]
    if a.check:
        for word, paths in (("stale", stale), ("stray", stray)):
            for p in paths:
                print(f"{word}: {p.relative_to(ROOT)}")
        return 1 if stale or stray else 0
    for p in stray:
        p.unlink()
    for p in stale:
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_bytes(files[p])
    print(f"{len(files)} files, {len(stale)} written")
    if a.sheet:
        review(a.sheet, files)
    if a.species:
        species_sheet(a.species, files)
    return 0


if __name__ == "__main__":
    sys.exit(main())
