#!/usr/bin/env python3
"""Fits the ChatGPT crystal drafts to the 16 px grid (docs/sprite-style.md).

Items: tools/textures/item_drafts/pool_crystals_raw.png (3 x 2: Life, Stamina, Mana Crystal, then shards no longer
used since the crystals come only from the world; only the top row is bound), fitted by
sprite_fit, bound in item_drafts/sheets.json as sheet "pool_crystals" (redrawn 2026-12-10 as cut crystal clusters).
Block faces: tools/vitals/crystal_drafts/prisms.png (Life, Stamina) and mana_prism.png (Mana), prism sides in one
layout of four vertical facet bands (2026-12-10; faces.png, the older facet-noise faces, is no longer bound), fitted
by block_fit to exile_core:block/<kind>_crystal. Each kind has its own ramp in
tools/textures/palette.json (life_crystal, stamina_crystal, mana_crystal). Run from the repository root.
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/textures"))
import item_drafts  # noqa: E402
from block_fit import face  # noqa: E402
from sprite_fit import keyed, ramp  # noqa: E402

KINDS = ("life", "stamina", "mana")
# Each kind's face: its draft sheet, how many squares the sheet holds and which one is the kind's.
FACES = {"life": ("prisms.png", 2, 0), "stamina": ("prisms.png", 2, 1), "mana": ("mana_prism.png", 1, 0)}
BLOCKS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/block"


def squares(img: np.ndarray, count: int) -> list[np.ndarray]:
    """The `count` filled squares of a row sheet, left to right, cut by their ink."""
    ink = img[..., 3] > 0
    cols = np.where(ink.any(0))[0]
    runs, start = [], cols[0]
    for a, b in zip(cols, cols[1:]):
        if b - a > 8:
            runs.append((start, a)); start = b
    runs.append((start, cols[-1]))
    if len(runs) != count:
        raise SystemExit(f"faces: {len(runs)} squares, wanted {count}")
    out = []
    for x0, x1 in runs:
        rows = np.where(ink[:, x0:x1 + 1].any(1))[0]
        m = 6  # trim the soft edge
        out.append(img[rows[0] + m:rows[-1] + 1 - m, x0 + m:x1 + 1 - m, :3])
    return out


def main() -> None:
    palette = json.loads((ROOT / "tools/textures/palette.json").read_text())["ramps"]
    sheet = json.loads((item_drafts.DRAFTS / "sheets.json").read_text())["pool_crystals"]
    item_drafts.SHEETS = {"pool_crystals": sheet}
    for name, im in item_drafts.sprites().items():
        im.save(item_drafts.path(name))
        print(name)
    for kind in KINDS:
        sheet, count, index = FACES[kind]
        part = squares(keyed(ROOT / "tools/vitals/crystal_drafts" / sheet), count)[index]
        tile = face(part.astype(float), [ramp(palette[f"{kind}_crystal"])])
        Image.fromarray(tile.astype(np.uint8), "RGB").save(BLOCKS / f"{kind}_crystal.png")
        print(f"exile_core:block/{kind}_crystal")


if __name__ == "__main__":
    main()
