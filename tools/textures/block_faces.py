"""Block faces from ChatGPT-drawn sheets (tools/textures/README.md): block_drafts/<sheet>.png, a grid of filled squares on
magenta, cut and fitted to 16 px by block_fit, bound to textures and ramps in block_drafts/faces.json. The drafts are not
repeatable, so they and their prompts (block_drafts/draft.sh) are committed; this step is.

    python3 tools/textures/block_faces.py                       # write the textures
    python3 tools/textures/block_faces.py --check               # exit 1 if a texture is stale
    python3 tools/textures/block_faces.py --bind SHEET COLS NAME...   # add a drawn sheet, each face on its nearest ramps
    python3 tools/textures/block_faces.py --sheet out.png       # every face at 1x and 4x

faces.json: {sheet: {"grid": [columns, rows], "cells": [{texture: {"ramps": [...], "cut": bool}}, ...]}}. A face with
"cut" keeps the draft's magenta as clear texels (a glass pane's inside); one with "alpha" (0-255) draws every texel that
opaque, for a translucent block (gel); every other face is opaque, as block_fit draws.
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from block_fit import face  # noqa: E402
from item_drafts import RAMPS, colours, path  # noqa: E402
from item_drafts_bind import nearest  # noqa: E402
from sprite_fit import cells, keyed  # noqa: E402

DRAFTS = Path(__file__).resolve().parent / "block_drafts"
TABLE = DRAFTS / "faces.json"


def table() -> dict:
    return json.loads(TABLE.read_text()) if TABLE.exists() else {}


def clear(part: np.ndarray, size: int = 16) -> np.ndarray:
    """Which texels most of whose cell is keyed magenta."""
    h, w = part.shape[:2]
    a = part[..., 3] > 0
    return np.array([[a[h * y // size:h * (y + 1) // size, w * x // size:w * (x + 1) // size].mean() < 0.5
                      for x in range(size)] for y in range(size)])


def solid(part: np.ndarray) -> np.ndarray:
    """A cut face's magenta filled with its neighbours' colour, so the fit votes only on what is drawn."""
    out = part.copy()
    ink = out[..., 3] > 0
    mean = out[ink][:, :3].mean(0) if ink.any() else np.zeros(3)
    out[~ink, :3], out[~ink, 3] = mean, 255
    return out


def faces() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}
    for sheet, spec in table().items():
        columns, rows = spec["grid"]
        for wanted, part in zip(spec["cells"], cells(keyed(DRAFTS / f"{sheet}.png"), columns, rows)):
            for name, how in wanted.items():
                if part is None:
                    raise SystemExit(f"{sheet}: no drawing for {name}")
                rgb = face(solid(part) if how.get("cut") else part, colours(how["ramps"]))
                alpha = np.where(clear(part), 0, 255) if how.get("cut") else np.full((16, 16), 255)
                if "alpha" in how:   # a translucent face (gel, tinted glass): every drawn texel this opaque
                    alpha = np.minimum(alpha, how["alpha"])
                out[name] = Image.fromarray(np.dstack([rgb, alpha]).astype(np.uint8), "RGBA")
    return out


def bind(sheet: str, columns: int, names: list[str], cut: set[str]) -> None:
    parts = list(cells(keyed(DRAFTS / f"{sheet}.png"), columns, -(-len(names) // columns)))
    spec = {"grid": [columns, -(-len(names) // columns)], "cells": []}
    for name, part in zip(names, parts):
        if part is None or name == "-":
            spec["cells"].append({})
            continue
        how = {"ramps": [r for r in nearest(solid(part)) if r in RAMPS]}
        if name in cut:
            how["cut"] = True
        spec["cells"].append({name: how})
    t = table()
    t[sheet] = spec
    TABLE.write_text(json.dumps(t, indent=1) + "\n")
    print(f"{sheet}: {sum(map(bool, spec['cells']))} faces bound")


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--sheet", type=Path)
    ap.add_argument("--bind", nargs="+")
    ap.add_argument("--cut", nargs="*", default=[])
    args = ap.parse_args()
    if args.bind:
        bind(args.bind[0], int(args.bind[1]), args.bind[2:], set(args.cut))
        return
    imgs = faces()
    if args.sheet:
        img = Image.new("RGBA", (len(imgs) * 72, 72), (34, 28, 24, 255))
        for i, im in enumerate(imgs.values()):
            img.alpha_composite(im.resize((64, 64), Image.NEAREST), (i * 72 + 4, 4))
        img.save(args.sheet)
        return
    stale = [n for n, im in imgs.items()
             if not path(n).exists() or not np.array_equal(np.array(Image.open(path(n)).convert("RGBA")), np.array(im))]
    if args.check:
        sys.exit("stale: " + ", ".join(stale) if stale else 0)
    for n in stale:
        path(n).parent.mkdir(parents=True, exist_ok=True)
        imgs[n].save(path(n))
    print(f"{len(stale)} of {len(imgs)} faces written")


if __name__ == "__main__":
    main()
