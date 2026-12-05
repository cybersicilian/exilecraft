#!/usr/bin/env python3
"""A 3D model as a Minecraft structure: mesh (OBJ or GLB) -> blocks of a palette -> structure template (.nbt) + preview.

The middle of the model-to-structure workflow (docs/structures-from-models.md). Shapes come from voxel.py (full,
slab, stairs, post); materials from the model's surface colour, matched in CIELAB to the nearest family of a palette
(tools/structures/palettes/*.json), then evened out by a majority vote over each block's neighbours so a noisy baked
texture reads as courses of stone, not confetti. Blocks the model leaves inside a shell can be written as air
(`--carve`) so placing the template clears the land or water there; otherwise air is not written and the template
only adds blocks.

    python3 -I tools/structures/mesh_to_blocks.py model.glb --palette tools/structures/palettes/grand_aester.json \
        --height 96 --fill shell --out build/aester_temple.nbt --preview build/aester_temple.png

Palette file: {"core": block for a solid inside, "families": [{"id", "color": "#rrggbb", "full", "slab"?,
"stairs"?, "wall"?}]}. A family without a slab, stair or wall block uses its full block where the shape is mostly
filled and leaves the rest empty. Needs numpy, scipy and Pillow.
"""
from __future__ import annotations

import argparse
import json
import sys
from collections import Counter
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage

sys.path.insert(0, str(Path(__file__).resolve().parent))
import mesh_io  # noqa: E402
import nbt_write  # noqa: E402
from voxel import SHAPES, Grid, voxelize  # noqa: E402

Family = dict[str, str]


def _lab(rgb: np.ndarray) -> np.ndarray:
    c = rgb.astype(float) / 255.0
    c = np.where(c > 0.04045, ((c + 0.055) / 1.055) ** 2.4, c / 12.92)
    xyz = c @ np.array([[0.4124, 0.3576, 0.1805], [0.2126, 0.7152, 0.0722], [0.0193, 0.1192, 0.9505]]).T
    xyz = xyz / np.array([0.95047, 1.0, 1.08883])
    f = np.where(xyz > 0.008856, np.cbrt(xyz), 7.787 * xyz + 16 / 116)
    return np.stack([116 * f[:, 1] - 16, 500 * (f[:, 0] - f[:, 1]), 200 * (f[:, 1] - f[:, 2])], axis=1)


def _hex(s: str) -> tuple[int, int, int]:
    s = s.lstrip("#")
    return int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16)


def families_of(grid: Grid, fams: list[Family], smooth: int) -> np.ndarray:
    """(X, Y, Z) int16 family index per surface block, -1 elsewhere."""
    pal = _lab(np.array([_hex(f["color"]) for f in fams]))
    nearest = np.argmin(((_lab(grid.rgb)[:, None, :] - pal[None]) ** 2).sum(-1), axis=1)
    fam = np.full(grid.size, -1, np.int16)
    fam.ravel()[grid.surface] = nearest
    filled = grid.codes > 0
    for _ in range(smooth):
        votes = np.stack([ndimage.uniform_filter((fam == i).astype(np.float32), 3) for i in range(len(fams))])
        fam = np.where(fam >= 0, np.argmax(votes, axis=0).astype(np.int16), fam)
    # blocks filled but not on the surface (a shell's inner skin) take the nearest surface block's family
    missing = filled & (fam < 0)
    if missing.any() and (fam >= 0).any():
        _, idx = ndimage.distance_transform_edt(fam < 0, return_indices=True)
        fam = np.where(missing, fam[tuple(idx)], fam)
    return fam


def states(grid: Grid, fam: np.ndarray, fams: list[Family], core: str, carve: bool):
    """Every placed block as ((x, y, z), name, props). glTF's frame is the game's: +x east, +y up, +z south."""
    xs, ys, zs = np.nonzero(grid.codes)
    for x, y, z in zip(xs.tolist(), ys.tolist(), zs.tolist()):
        shape = SHAPES[grid.codes[x, y, z]]
        f = fams[fam[x, y, z]] if fam[x, y, z] >= 0 else {"full": core}
        if shape.kind == "air":
            continue
        if shape.kind == "slab" and "slab" in f:
            yield (x, y, z), f["slab"], {"type": shape.half, "waterlogged": "false"}
        elif shape.kind == "stairs" and "stairs" in f:
            yield (x, y, z), f["stairs"], {"facing": shape.facing, "half": shape.half, "shape": "straight",
                                           "waterlogged": "false"}
        elif shape.kind == "post" and "wall" in f:
            yield (x, y, z), f["wall"], {"up": "true", "north": "none", "south": "none", "east": "none",
                                         "west": "none", "waterlogged": "false"}
        elif shape.kind in ("full", "stairs") or bin(int(grid.codes[x, y, z])).count("1") >= 4:
            yield (x, y, z), f["full"], {}
    if carve:
        for x, y, z in zip(*[a.tolist() for a in np.nonzero(grid.carve)]):
            yield (x, y, z), "minecraft:air", {}


def crop(blocks: list) -> tuple[tuple[int, int, int], list]:
    """The blocks shifted so their bounding box starts at 0, 0, 0, with its size: a template's base is then its
    lowest block (y 0), which is where a placed site meets the ground."""
    if not blocks:
        return (1, 1, 1), []
    lo = [min(b[0][i] for b in blocks) for i in range(3)]
    hi = [max(b[0][i] for b in blocks) for i in range(3)]
    size = tuple(int(h - l + 1) for l, h in zip(lo, hi))
    return size, [((x - lo[0], y - lo[1], z - lo[2]), name, props) for (x, y, z), name, props in blocks]


def preview(grid: Grid, fam: np.ndarray, fams: list[Family], core: str, path: Path, px: int) -> None:
    """Front (from the south), side (from the east) and top views side by side, shaded by depth."""
    colour = np.array([_hex(f["color"]) for f in fams] + [(128, 128, 128)], float)
    filled = grid.codes > 0
    idx = np.where(fam >= 0, fam, len(fams))
    views = []
    for axis, flip in ((2, True), (0, True), (1, True)):
        occ = np.flip(filled, axis) if flip else filled
        ids = np.flip(idx, axis) if flip else idx
        hit = occ.any(axis)
        depth = np.argmax(occ, axis)
        pick = np.take_along_axis(ids, np.expand_dims(depth, axis), axis).squeeze(axis)
        shade = 1.0 - 0.55 * depth / max(occ.shape[axis], 1)
        img = colour[pick] * shade[..., None]
        img[~hit] = (236, 236, 240)
        img = img.astype(np.uint8)
        if axis == 1:  # top view (x, z) after the flip of y: x across, north at the top
            img = img.transpose(1, 0, 2)
        elif axis == 2:  # from the south (x, y): east on the right, y up
            img = np.flip(img.transpose(1, 0, 2), 0)
        else:  # from the east (y, z): north on the right, y up
            img = np.flip(np.flip(img, 0), 1)
        views.append(img)
    h = max(v.shape[0] for v in views)
    pad = np.full((h, 4, 3), 255, np.uint8)
    row = []
    for v in views:
        row += [np.pad(v, ((0, h - v.shape[0]), (0, 0), (0, 0)), constant_values=255), pad]
    sheet = Image.fromarray(np.concatenate(row[:-1], axis=1))
    sheet.resize((sheet.width * px, sheet.height * px), Image.NEAREST).save(path)


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("mesh", type=Path)
    ap.add_argument("--palette", type=Path, required=True)
    sizing = ap.add_mutually_exclusive_group(required=True)
    sizing.add_argument("--height", type=float, help="the model's height in blocks")
    sizing.add_argument("--scale", type=float, help="blocks per mesh unit")
    ap.add_argument("--up", choices=("y", "z"), default="y", help="an OBJ's up axis (GLB is always y)")
    ap.add_argument("--fill", choices=("solid", "shell", "surface"), default="shell")
    ap.add_argument("--shell", type=int, default=1, help="shell wall thickness in blocks")
    ap.add_argument("--carve", action="store_true", help="write the shell's inside as air")
    ap.add_argument("--inside", choices=("parity", "flood"), default="parity",
                    help="parity: every part a closed solid (built models); flood: fill round the surface (generated)")
    ap.add_argument("--paint", nargs="*", default=[], help="material names that colour the blocks they lie on")
    ap.add_argument("--smooth", type=int, default=1, help="majority-vote passes over materials")
    ap.add_argument("--out", type=Path, required=True)
    ap.add_argument("--preview", type=Path)
    ap.add_argument("--px", type=int, default=3, help="preview pixels per block")
    args = ap.parse_args()

    palette = json.loads(args.palette.read_text())
    fams: list[Family] = palette["families"]
    grid = voxelize(mesh_io.load(args.mesh, args.up), args.height, args.scale, args.fill, args.shell, args.inside,
                    frozenset(args.paint))
    fam = families_of(grid, fams, args.smooth)
    size, blocks = crop(list(states(grid, fam, fams, palette["core"], args.carve)))
    nbt_write.write_template(args.out, size, blocks)
    if args.preview:
        preview(grid, fam, fams, palette["core"], args.preview, args.px)
    counts = Counter(name for _, name, _ in blocks)
    shapes = Counter(SHAPES[c].kind for c in grid.codes[grid.codes > 0].tolist())
    print(json.dumps({"size": size, "blocks": len(blocks), "shapes": dict(shapes),
                      "by_block": dict(counts.most_common())}, indent=1))
    return 0


if __name__ == "__main__":
    sys.exit(main())
