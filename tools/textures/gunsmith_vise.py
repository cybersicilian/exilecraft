#!/usr/bin/env python3
"""The Gunsmith's Vise (#492), drawn by pixel_style's rules on palette.json ramps.

The model (exile_tinkers:block/gunsmith_vise) has no UVs, so each face samples the texture where it sits in the
block: the base's top rows 2-13 and its sides rows 12-15; each jaw's sides rows 6-11, columns 4-11; the screw a
2 px square. So each texture is drawn whole and tiles, with its tell-tale where its faces look:
- vise_base: a blackened cast-iron bed with a bright lip along its top edge and four bolt heads on top.
- vise_jaw: steel jaws whose faces are cut with upright serrations to grip a stock or barrel.
- vise_screw: a threaded steel rod, its thread running on the diagonal.

    python3 tools/textures/gunsmith_vise.py            # write the textures
    python3 tools/textures/gunsmith_vise.py --check    # exit 1 if any output is stale
"""
from __future__ import annotations

import argparse
import io
import json
import sys
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from pixel_style import N, Canvas, bevel, clumps  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "mods/exile-tinkers/src/main/resources/assets/exile_tinkers/textures/block"
RAMPS: dict[str, list[str]] = json.loads((Path(__file__).parent / "palette.json").read_text())["ramps"]
YY, XX = np.mgrid[0:N, 0:N]


def vise_base() -> Canvas:
    c = Canvas("blackened_iron", 3)
    c.set(np.ones((N, N), bool), clumps(9601, [2, 3, 4], [2, 5, 2]))
    c.set(YY == 12, 5)   # the bed's lip, where the side meets the top
    c.set(YY == 15, 1)   # its foot in shadow
    for x, y in ((3, 3), (12, 3), (3, 10), (12, 10)):  # bolt heads on the bed
        c.mat[y, x], c.idx[y, x] = "iron", 5
        c.mat[y, x + 1], c.idx[y, x + 1] = "iron", 3
        c.idx[y + 1, x + 1] = 1
    return c


def vise_jaw() -> Canvas:
    c = Canvas("steel", 4)
    c.set(np.ones((N, N), bool), clumps(9701, [3, 4, 5], [2, 5, 2]))
    label = np.where((YY >= 6) & (YY < 12), 1, 2)  # the gripping face, and the jaw's body above and below it
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=1, hi=6)
    teeth = (YY >= 6) & (YY < 12) & (XX % 2 == 1)
    c.set(teeth, 2)      # serrations cut into the face
    c.set((YY == 6) & (XX % 2 == 0), 6)
    return c


def vise_screw() -> Canvas:
    c = Canvas("steel", 3)
    c.set(np.ones((N, N), bool), np.choose((XX + YY) % 4, [5, 4, 2, 1]))  # the thread on the diagonal
    return c


DESIGNS: dict[str, Callable[[], Canvas]] = {"vise_base": vise_base, "vise_jaw": vise_jaw, "vise_screw": vise_screw}


def png(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG")
    return buf.getvalue()


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    OUT.mkdir(parents=True, exist_ok=True)
    imgs = {n: fn().render(RAMPS) for n, fn in DESIGNS.items()}
    stale = [n for n, im in imgs.items() if not (OUT / f"{n}.png").exists() or (OUT / f"{n}.png").read_bytes() != png(im)]
    if args.check:
        if stale:
            sys.exit(f"{len(stale)} stale, e.g. {stale[0]}")
        print("vise textures up to date")
        return
    for n, im in imgs.items():
        (OUT / f"{n}.png").write_bytes(png(im))
    print(f"wrote {len(imgs)} vise textures")


if __name__ == "__main__":
    main()
