#!/usr/bin/env python3
"""A structure template (.nbt) as a Wavefront OBJ of its blocks: full cubes, slabs, stairs and wall posts in their
shapes, one material per palette colour, so a converted model can be judged as blocks in Blender (File > Import >
Wavefront, or `bpy.ops.wm.obj_import`) before a game boots. General: any template, any palette; blocks the palette
doesn't name are grey. Faces between two full opaque blocks are dropped and vertices shared, so a large template
stays light. No third-party packages.

    python3 -I tools/structures/blocks_obj.py x.nbt --palette tools/structures/palettes/<site>.json --out x_blocks.obj

The OBJ is Z-up for Blender (game x east, y up, z south become Blender x, z, -y).
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import templates  # noqa: E402

Box = tuple[tuple[float, float, float], tuple[float, float, float]]
UNIT: Box = ((0, 0, 0), (1, 1, 1))
STEP = {"north": ((0, 0), (1, 0.5)), "south": ((0, 0.5), (1, 1)), "west": ((0, 0), (0.5, 1)),
        "east": ((0.5, 0), (1, 1))}  # the high step's quarter: (x0, z0), (x1, z1)
SIDES = (((-1, 0, 0), 0, 0), ((1, 0, 0), 0, 1), ((0, -1, 0), 1, 0), ((0, 1, 0), 1, 1), ((0, 0, -1), 2, 0),
         ((0, 0, 1), 2, 1))


def boxes(name: str, props: dict) -> list[Box]:
    """A block's solid parts in game coordinates (x east, y up, z south) within its unit cube."""
    if name.endswith("_slab"):
        return [((0, 0.5, 0), (1, 1, 1))] if props.get("type") == "top" else [((0, 0, 0), (1, 0.5, 1))]
    if name.endswith("_stairs"):
        top = props.get("half") == "top"
        base: Box = ((0, 0.5, 0), (1, 1, 1)) if top else ((0, 0, 0), (1, 0.5, 1))
        (x0, z0), (x1, z1) = STEP[props.get("facing", "north")]
        return [base, ((x0, 0, z0), (x1, 0.5, z1)) if top else ((x0, 0.5, z0), (x1, 1, z1))]
    if name.endswith("_wall"):
        return [((0.25, 0, 0.25), (0.75, 1, 0.75))]
    return [UNIT]


def palette_colours(path: Path) -> dict[str, str]:
    out: dict[str, str] = {}
    for fam in json.loads(path.read_text())["families"]:
        for key in ("full", "slab", "stairs", "wall"):
            if key in fam:
                out[fam[key]] = fam["color"]
    return out


def write(nbt: Path, palette: Path, out: Path) -> dict[str, int]:
    root = templates.read_nbt(nbt.read_bytes())
    states = root["palette"]
    colours = palette_colours(palette)
    placed = []
    opaque: set[tuple[int, int, int]] = set()
    for b in root["blocks"]:
        st = states[b["state"]]
        if st["Name"] in ("minecraft:air", "minecraft:cave_air", "minecraft:structure_void"):
            continue
        pos = tuple(b["pos"])
        parts = boxes(st["Name"], st.get("Properties", {}))
        if parts == [UNIT] and "glass" not in st["Name"]:
            opaque.add(pos)
        placed.append((pos, colours.get(st["Name"], "#808080"), parts))
    verts: dict[tuple[float, float, float], int] = {}
    faces: dict[str, list[list[int]]] = {}

    def vid(p: tuple[float, float, float]) -> int:
        if p not in verts:
            verts[p] = len(verts) + 1
        return verts[p]

    for (x, y, z), colour, parts in placed:
        for lo, hi in parts:
            for (dx, dy, dz), axis, end in SIDES:
                flush = (lo[axis] == 0) if end == 0 else (hi[axis] == 1)
                if flush and (x, y, z) in opaque and (x + dx, y + dy, z + dz) in opaque:
                    continue
                a, b2 = [i for i in range(3) if i != axis]
                quad = []
                for u, v in ((0, 0), (0, 1), (1, 1), (1, 0)):
                    p = [0.0, 0.0, 0.0]
                    p[axis] = (lo, hi)[end][axis]
                    p[a] = (lo, hi)[u][a]
                    p[b2] = (lo, hi)[v][b2]
                    quad.append(vid((x + p[0], -(z + p[2]), y + p[1])))  # Blender: x, -z, y up
                if (end == 1) == (axis == 1):  # keep every face wound outward after the axis swap
                    quad.reverse()
                faces.setdefault(colour, []).append(quad)
    mtl = out.with_suffix(".mtl")
    with mtl.open("w") as f:
        for colour in faces:
            rgb = [int(colour.lstrip("#")[i:i + 2], 16) / 255 for i in (0, 2, 4)]
            f.write(f"newmtl c{colour.lstrip('#')}\nKd {rgb[0]:.4f} {rgb[1]:.4f} {rgb[2]:.4f}\n")
    with out.open("w") as f:
        f.write(f"mtllib {mtl.name}\n")
        for (vx, vy, vz) in verts:
            f.write(f"v {vx:g} {vy:g} {vz:g}\n")
        for colour, quads in faces.items():
            f.write(f"usemtl c{colour.lstrip('#')}\n")
            f.writelines(f"f {q[0]} {q[1]} {q[2]} {q[3]}\n" for q in quads)
    return {"blocks": len(placed), "verts": len(verts), "faces": sum(len(q) for q in faces.values())}


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("nbt", type=Path)
    ap.add_argument("--palette", type=Path, required=True)
    ap.add_argument("--out", type=Path, required=True)
    args = ap.parse_args()
    print(json.dumps(write(args.nbt, args.palette, args.out)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
