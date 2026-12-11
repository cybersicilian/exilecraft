#!/usr/bin/env python3
"""The machine upgrade grade blocks' models and blockstates (#2602; multiblock/upgrade/UpgradeBlocks).

    python3 tools/textures/upgrade_blocks.py [--check]

Faces are fitted by block_faces.py from block_drafts/blocks_05.png into textures/block/upgrade/: a face per kind
(speed, efficiency, capacity, processing, yield, extender) and its lit twin, a side per grade metal (brass, bronze,
cobalt), a face per core and the cores' casing. An upgrade is a cube of its grade's metal with its kind's plate standing
half a texel proud on each side (the plate's middle 10 texels, where the face draws its emblem); addon_used=true swaps
in the lit plate. A core is a column: its face on the ends, the casing round the sides.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/assets/exile_core"
GRADES = ("brass", "bronze", "cobalt")
KINDS = ("speed", "efficiency", "capacity", "processing", "yield")
SIDES = ("north", "south", "east", "west")


def tex(name: str) -> str:
    return f"exile_core:block/upgrade/{name}"


def plates() -> list[dict]:
    """The kind's plate on each side: 10x10 texels, half a texel proud, its edges in the grade's metal."""
    out = []
    spans = {"north": ([3, 3, -0.5], [13, 13, 0]), "south": ([3, 3, 16], [13, 13, 16.5]),
             "west": ([-0.5, 3, 3], [0, 13, 13]), "east": ([16, 3, 3], [16.5, 13, 13])}
    for side, (frm, to) in spans.items():
        size = [t - f for f, t in zip(frm, to)]   # x, y, z extents
        across = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}
        faces = {d: {"uv": [0, 0, size[a], size[b]], "texture": "#metal"}
                 for d, (a, b) in across.items() if d != side}
        opposite = {"north": "south", "south": "north", "east": "west", "west": "east"}[side]
        faces.pop(opposite, None)   # the face against the cube is never seen
        faces[side] = {"uv": [3, 3, 13, 13], "texture": "#plate"}
        out.append({"from": frm, "to": to, "faces": faces})
    return out


def upgrade_model(metal: str, plate: str) -> dict:
    cube = {"from": [0, 0, 0], "to": [16, 16, 16],
            "faces": {d: {"texture": "#metal", "cullface": d} for d in (*SIDES, "up", "down")}}
    return {"parent": "minecraft:block/block",
            "textures": {"particle": tex(metal), "metal": tex(metal), "plate": tex(plate)},
            "elements": [cube, *plates()]}


def files() -> dict[Path, dict]:
    out: dict[Path, dict] = {}

    def upgrade(block: str, metal: str, kind: str) -> None:
        out[ASSETS / f"models/block/{block}.json"] = upgrade_model(metal, kind)
        out[ASSETS / f"models/block/{block}_lit.json"] = upgrade_model(metal, kind + "_lit")
        out[ASSETS / f"blockstates/{block}.json"] = {"variants": {
            "addon_used=false": {"model": f"exile_core:block/{block}"},
            "addon_used=true": {"model": f"exile_core:block/{block}_lit"}}}

    for g in GRADES:
        for k in KINDS:
            upgrade(f"{g}_{k}_upgrade", f"{g}_side", k)
        core = f"{g}_machine_core"
        out[ASSETS / f"models/block/{core}.json"] = {"parent": "minecraft:block/cube_column",
                                                     "textures": {"end": tex(f"{g}_core"), "side": tex("casing")}}
    upgrade("upgrade_extender", "casing", "extender")
    return out


def main() -> None:
    check = "--check" in sys.argv
    stale = []
    for p, data in files().items():
        text = json.dumps(data, indent=2) + "\n"
        if p.exists() and p.read_text() == text:
            continue
        stale.append(p)
        if not check:
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(text)
    if check:
        for p in stale:
            print(f"stale: {p.relative_to(ASSETS)}")
        sys.exit(1 if stale else 0)
    print(f"{len(files())} files, {len(stale)} written")


if __name__ == "__main__":
    main()
