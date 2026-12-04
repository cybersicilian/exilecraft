#!/usr/bin/env python3
"""Paint a GeckoLib (Bedrock) entity model: re-pack its box UVs and paint its HD skin and glowmask.

    python3 tools/textures/geo_paint.py MODEL.geo.json MATERIALS.json OUT_GEO OUT_TEXTURE [--density 2] [--check]

The model may come from anywhere (ChatGPT drafts it, Blockbench edits it): every cube's ``uv`` is replaced by a
fresh, overlap-free box-UV packing in model pixels, and the sheet grows from 256 x 256 until it fits. The texture is
painted at ``--density`` texels a model pixel by ``skin.py`` (the model still declares its size in model pixels;
GeckoLib divides UVs by it, so the larger PNG just carries more detail). MATERIALS names each bone's look, and a bone
without an entry takes its parent's:

    {"maul": {"material": "slag", "finish": ["cracks"]}, "visor": {"material": "ember"}}

``material`` is a ramp of tools/textures/palette.json; the finishes are listed in skin.py. Writes OUT_GEO (the model
with its new UVs and texture size) and OUT_TEXTURE plus ``*_glowmask.png`` beside it, the name GeckoLib's glowing layer
looks for. ``--check`` exits 1 when any output on disk differs.
"""
from __future__ import annotations

import argparse
import io
import json
import os
import sys

import numpy as np
from PIL import Image

from entity_sheet import png
from skin import Skin

Cube = tuple[str, int, dict]  # bone, index within the bone, the cube's JSON


def cubes(geo: dict) -> tuple[list[Cube], dict[str, str | None]]:
    """Every cube in bone order, and each bone's parent."""
    out: list[Cube] = []
    parents: dict[str, str | None] = {}
    for bone in geo["bones"]:
        parents[bone["name"]] = bone.get("parent")
        for i, cube in enumerate(bone.get("cubes", [])):
            out.append((bone["name"], i, cube))
    return out, parents


def look(bone: str, parents: dict[str, str | None], materials: dict) -> dict:
    at: str | None = bone
    while at is not None:
        if at in materials:
            return materials[at]
        at = parents.get(at)
    raise ValueError(f"bone {bone} and none of its parents has a material")


def size(cube: dict, k: int) -> tuple[int, int, int]:
    """A cube's size in texels: a model may use fractions of a pixel down to one texel (half a pixel at k = 2), so a
    delicate rod or a filigree wire is one texel wide and still on the grid."""
    w, h, d = (float(s) * k for s in cube["size"])
    if any(abs(s - round(s)) > 1e-6 or s < 0 for s in (w, h, d)):
        raise ValueError(f"cube size {cube['size']} is not whole texels at {k} a pixel")
    return int(round(w)), int(round(h)), int(round(d))


def pack(dims: list[tuple[int, int, int]], k: int = 1, start: int = 256) -> tuple[list[tuple[int, int]], int, int]:
    """Shelf-pack box-UV regions (2d + 2w by d + h, in texels), tallest first, into the smallest sheet from ``start``
    square model pixels up (K times that in texels): 256 for a boss, less for a small model such as a projectile."""
    order = sorted(range(len(dims)), key=lambda i: (-(dims[i][2] + dims[i][1]), -dims[i][0], i))
    small = [(n * k, n * k) for n in (32, 64, 128) if n >= start]
    for width, height in (*small, (256 * k, 256 * k), (512 * k, 256 * k), (512 * k, 512 * k), (1024 * k, 512 * k),
                          (1024 * k, 1024 * k)):
        x = y = shelf = 0
        uv = [(0, 0)] * len(dims)
        fits = True
        for i in order:
            w, h, d = dims[i]
            rw, rh = max(1, 2 * d + 2 * w), max(1, d + h)
            if rw > width:
                fits = False
                break
            if x + rw > width:
                x, y, shelf = 0, y + shelf, 0
            uv[i] = (x, y)
            x += rw
            shelf = max(shelf, rh)
        if fits and y + shelf <= height:
            return uv, width, height
    raise ValueError("the model's cubes don't fit a 1024 x 1024 sheet")


def paint(geo: dict, materials: dict, k: int, start: int = 256) -> tuple[dict, np.ndarray, np.ndarray]:
    found, parents = cubes(geo)
    dims = [size(c, k) for _, _, c in found]
    uv, width, height = pack(dims, k, start)
    desc = geo.setdefault("description", {})
    desc["texture_width"], desc["texture_height"] = width // k, height // k
    skin = Skin(width // k, height // k, k)
    for (bone, i, cube), (u, v), (w, h, d) in zip(found, uv, dims):
        cube["uv"] = [u / k if u % k else u // k, v / k if v % k else v // k]
        skin.cube(f"{bone}#{i}", (u, v, w, h, d), look(bone, parents, materials))  # in texels
    base, glow = skin.images()
    return geo, base, glow


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("model")
    ap.add_argument("materials")
    ap.add_argument("out_geo")
    ap.add_argument("out_texture")
    ap.add_argument("--density", type=int, default=2, help="texels per model pixel (default 2, a 32x look)")
    ap.add_argument("--check", action="store_true", help="exit 1 if any output is stale")
    args = ap.parse_args()
    with open(args.model) as f:
        source = json.load(f)
    with open(args.materials) as f:
        materials = json.load(f)
    geo = source["minecraft:geometry"][0]
    _, base, glow = paint(geo, materials, args.density)
    glow_path = args.out_texture[:-4] + "_glowmask.png"
    outputs = {args.out_geo: (json.dumps(source, indent=2) + "\n").encode(), args.out_texture: png(base),
               glow_path: png(glow)}
    stale = []
    for path, data in outputs.items():
        if args.check:
            if path.endswith(".png"):
                want = np.asarray(Image.open(io.BytesIO(data)).convert("RGBA"))
                same = os.path.exists(path) and np.array_equal(np.asarray(Image.open(path).convert("RGBA")), want)
            else:
                same = os.path.exists(path) and open(path, "rb").read() == data
            if not same:
                stale.append(path)
        else:
            os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
            with open(path, "wb") as f:
                f.write(data)
            print("wrote", os.path.normpath(path))
    if stale:
        print("stale:", ", ".join(stale))
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
