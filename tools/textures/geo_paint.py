#!/usr/bin/env python3
"""Paint a GeckoLib (Bedrock) entity model: re-pack its box UVs and paint its HD skin and glowmask.

    python3 tools/textures/geo_paint.py MODEL.geo.json MATERIALS.json OUT_GEO OUT_TEXTURE [--density 2] [--check]

The model may come from anywhere (ChatGPT drafts it, Blockbench edits it): every cube's ``uv`` is replaced by a
fresh, overlap-free box-UV packing in model pixels, and the sheet grows from 256 x 256 until it fits. The texture is
painted at ``--density`` texels a model pixel by ``skin.py`` (the model still declares its size in model pixels;
GeckoLib divides UVs by it, so the larger PNG just carries more detail). MATERIALS names each bone's look, and a bone
without an entry takes its parent's:

    {"maul": {"material": "slag", "finish": ["cracks"]}, "visor": {"material": "ember"}}

``material`` is a ramp of tools/textures/palette.json; the finishes are listed in skin.py. ``"same": OTHER`` on a
bone's own entry makes its cubes wear OTHER's skin (the same UVs, cube by cube, sizes equal), for a part repeated
many times down one body (``shared``). Writes OUT_GEO (the model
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
from skin_form import Form, FormSkin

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
    tight = pack_tight(dims, order, k, 1024 * k, 1024 * k)
    if tight is not None:
        return tight, 1024 * k, 1024 * k
    raise ValueError("the model's cubes don't fit a 1024 x 1024 sheet")


def pack_tight(dims: list[tuple[int, int, int]], order: list[int], k: int, width: int,
               height: int) -> list[tuple[int, int]] | None:
    """Where shelves don't fit (a giant: Kaplan): each box, biggest first, at the first spot, row by row, where its
    faces land on empty sheet. A box-UV region is two rows, the top and bottom faces (2w by d) set in d from its left
    over the four sides (2d + 2w by h), so the d x d corners beside the top row are empty and smaller boxes nest there.
    Searched a model pixel at a time (K texels), with a summed-area table of what is taken."""
    cells = np.zeros((height // k + 1, width // k + 1), dtype=np.int32)  # taken, in model pixels; padded by one

    def free(x: int, y: int, w: int, h: int, table: np.ndarray) -> np.ndarray:
        """For every corner (y, x) on the sheet, whether the w x h rectangle offset (x, y) from it is all free."""
        rows, cols = table.shape[0] - h - y, table.shape[1] - w - x
        if rows <= 0 or cols <= 0:
            return np.zeros((0, 0), dtype=bool)
        s = (table[y + h:y + h + rows, x + w:x + w + cols] - table[y:y + rows, x + w:x + w + cols]
             - table[y + h:y + h + rows, x:x + cols] + table[y:y + rows, x:x + cols])
        return s == 0

    uv = [(0, 0)] * len(dims)
    for i in order:
        w, h, d = (-(-v // k) for v in dims[i])  # model pixels, rounded up
        table = np.zeros((cells.shape[0] + 1, cells.shape[1] + 1), dtype=np.int64)
        table[1:, 1:] = cells.cumsum(0).cumsum(1)
        rows = height // k - (d + h) + 1
        cols = width // k - (2 * d + 2 * w) + 1
        if rows <= 0 or cols <= 0:
            return None
        top = free(d, 0, 2 * w, d, table)[:rows, :cols]
        sides = free(0, d, 2 * d + 2 * w, h, table)[:rows, :cols]
        spots = np.argwhere(top & sides)
        if len(spots) == 0:
            return None
        y, x = (int(v) for v in spots[0])
        cells[y:y + d, x + d:x + d + 2 * w] = 1
        cells[y + d:y + d + h, x:x + 2 * d + 2 * w] = 1
        uv[i] = (x * k, y * k)
    return uv


def shared(found: list[Cube], dims: list[tuple[int, int, int]], materials: dict) -> dict[int, int]:
    """Cubes that wear another bone's skin: a bone whose own materials entry says ``"same": OTHER`` takes the UVs of
    OTHER's cubes in order (each the same size), so a part repeated down a body (the Sapper Leviathan's ring plates)
    is painted once and the sheet stays small. By cube index: the cube whose region it reuses."""
    index = {(bone, i): n for n, (bone, i, _) in enumerate(found)}
    out: dict[int, int] = {}
    for n, (bone, i, _) in enumerate(found):
        spec = materials.get(bone)
        src = spec.get("same") if isinstance(spec, dict) else None
        if not src:
            continue
        m = index.get((src, i))
        while m is not None and m in out:
            m = out[m]
        if m is None or dims[m] != dims[n]:
            raise ValueError(f"{bone} cube {i} has no cube of the same size on {src} to share a skin with")
        out[n] = m
    return out


def paint(geo: dict, materials: dict, k: int, start: int = 256,
          sheets: dict[str, np.ndarray] | None = None, form: bool = True,
          hidden: set[str] = frozenset()) -> tuple[dict, np.ndarray, np.ndarray]:
    """Re-packs the model's UVs and paints its skin and glowmask. ``sheets``, if given, also gets ``"heat"``: the heat
    sheet (skin.py's ``heat`` finish), drawn over the skin in game rather than cut from it as the glowmask is. ``form`` shades the model as one body
    (``skin_form.py``); without it each box is painted alone. ``hidden``: bones
    not there at rest, which cast no shade on the rest."""
    found, parents = cubes(geo)
    dims = [size(c, k) for _, _, c in found]
    share = shared(found, dims, materials)
    own = [n for n in range(len(found)) if n not in share]
    packed, width, height = pack([dims[n] for n in own], k, start)
    uv = [(0, 0)] * len(found)
    for n, at in zip(own, packed):
        uv[n] = at
    for n, m in share.items():
        uv[n] = uv[m]
    desc = geo.setdefault("description", {})
    desc["texture_width"], desc["texture_height"] = width // k, height // k
    for n, ((_, _, cube), (u, v)) in enumerate(zip(found, uv)):
        cube["uv"] = [u / k if u % k else u // k, v / k if v % k else v // k]
    if form:
        body = Form(geo, set(hidden) | {b["name"] for b in geo["bones"] if "stump" in b["name"]})
        skin = FormSkin(width // k, height // k, k, body)
    else:
        skin = Skin(width // k, height // k, k)
    for n, ((bone, i, cube), (u, v), (w, h, d)) in enumerate(zip(found, uv, dims)):
        if n not in share:
            spec = look(bone, parents, materials)
            if spec.get("cells"):  # built of blocks: the painter lines its squares up on the model's grid
                spec = {**spec, "origin": cube["origin"], "size": cube["size"]}
            if form:
                skin.cube_on(f"{bone}#{i}", (u, v, w, h, d), spec, cube)  # in texels
            else:
                skin.cube(f"{bone}#{i}", (u, v, w, h, d), spec)
    base, glow = skin.images()
    hollow(geo, materials, parents, base, glow, k)
    if sheets is not None:
        sheets["heat"] = skin.heat_image()
    return geo, base, glow


def hollow(geo: dict, materials: dict, parents: dict[str, str | None], base: np.ndarray, glow: np.ndarray,
           k: int) -> None:
    """Clear (alpha 0, which the game's translucent shader discards) every texel of a ``gel`` face that lies inside
    the body, so a see-through body built of stacked boxes draws as one shell, not a stack of panes. A texel is inside
    when the space just outside it lies in another unturned cube of its bone, or, in a ``layered`` look (a body of
    stepped layers of crossed boxes), when a cube of the bone listed earlier has a face in the same plane over it (of
    two flush faces, one draws). A look's ``shell`` names a body that several bones make up (a tier on a tier that
    wobbles on it): their cubes cover each other's faces too, shrunk
    across the face by the look's ``inset`` (3 pixels unless it says), so the seam stays covered while the parts move a
    little against each other. A look's ``on`` names a shell the bone lies on (a rind on a body): the shell covers its
    faces (with no inset), but it hides none of the shell's. Cubes of one bone never move apart, so what is covered at
    rest stays covered. A bone turned at rest, or under a turned bone, still hollows itself but takes no part in a
    shell, whose cubes are compared where they stand at rest."""
    from geo_preview import faces
    turned: dict[str, bool] = {}
    for bone in geo["bones"]:
        turned[bone["name"]] = bool(bone.get("rotation") and any(bone["rotation"])) or turned.get(bone.get("parent"), False)
    Box = tuple[np.ndarray, np.ndarray]
    own: dict[str, list[Box]] = {}
    shells: dict[str, list[tuple[str, Box]]] = {}
    specs: dict[str, dict] = {}
    for bone in geo["bones"]:
        flat = [c for c in bone.get("cubes", []) if "rotation" not in c]
        if not flat:
            continue
        spec = look(bone["name"], parents, materials)
        if "gel" not in spec.get("finish", []):
            continue
        specs[bone["name"]] = spec
        own[bone["name"]] = [(np.array(c["origin"], float), np.array(c["origin"], float) + np.array(c["size"], float))
                             for c in flat]
        if spec.get("shell") and not turned[bone["name"]]:
            shells.setdefault(spec["shell"], []).extend((bone["name"], b) for b in own[bone["name"]])
    for bone in geo["bones"]:
        name = bone["name"]
        if name not in own:
            continue
        spec = specs[name]
        inset = float(spec.get("inset", 3.0))
        layered = "layered" in spec.get("finish", [])
        whole = not turned[name]
        foreign = [b for other, b in shells.get(spec.get("shell"), []) if other != name] \
            if spec.get("shell") and whole else []
        lying = [b for _, b in shells.get(spec["on"], [])] if spec.get("on") and whole else []
        flat = [c for c in bone.get("cubes", []) if "rotation" not in c]
        for n_cube, c in enumerate(flat):
            for (fx, fy, fw, fh), o, s, t in faces(c):
                w, h = int(round(fw * k)), int(round(fh * k))
                if w <= 0 or h <= 0:
                    continue
                normal = np.cross(s, t) / np.linalg.norm(np.cross(s, t))
                across = 1.0 - np.abs(normal)  # the face's own two axes
                lo_f, hi_f = np.minimum(o, o + s + t) - 0.02, np.maximum(o, o + s + t) + 0.02
                ii, jj = np.meshgrid((np.arange(w) + 0.5) / w, (np.arange(h) + 0.5) / h)
                p = o + s * ii[..., None] + t * jj[..., None]
                out, inn = p + 0.01 * normal, p - 0.01 * normal
                cover = np.zeros((h, w), dtype=bool)
                boxes = [(i, lo, hi) for i, (lo, hi) in enumerate(own[name]) if i != n_cube]
                boxes += [(-1, lo + inset * across, hi - inset * across) for lo, hi in foreign]
                boxes += [(-1, lo, hi) for lo, hi in lying]
                for i, lo, hi in boxes:
                    if np.any(hi < lo_f) or np.any(lo > hi_f):
                        continue
                    outside = np.all((out > lo + 1e-6) & (out < hi - 1e-6), axis=-1)
                    cover |= outside
                    if layered and 0 <= i < n_cube:  # an earlier cube's face in the same plane draws instead
                        cover |= np.all((inn > lo + 1e-6) & (inn < hi - 1e-6), axis=-1) & ~outside
                ys, xs = np.nonzero(cover)
                base[int(round(fy * k)) + ys, int(round(fx * k)) + xs, 3] = 0
                glow[int(round(fy * k)) + ys, int(round(fx * k)) + xs, 3] = 0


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
