"""The working blocks (#1838) in Blender, for looking at and judging the models: each block an empty with its still
model and every moving part as a child object of its own, laid out in a grid in the collection "Exile works (#1838)".

Run inside Blender (the MCP's execute_blender_code, or the Text editor):

    import runpy; runpy.run_path("<repo>/tools/textures/works_blender.py", run_name="__main__")

or headless: `blender --python tools/textures/works_blender.py`. Re-running replaces that collection's objects only;
nothing else in the scene is touched. The models are read from the mods' assets as working_blocks.py wrote them;
edit those generators, not the meshes here. General import code: tools/blender/block_model.py.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent
sys.path.insert(0, str(ROOT / "tools/blender"))
import block_model as bm  # noqa: E402

COLLECTION = "Exile works (#1838)"
ROOTS: bm.Roots = {"exile_core": ROOT / "mods/exile-core/src/main/resources/assets/exile_core",
                   "exile_commons": ROOT / "mods/exile-commons/src/main/resources/assets/exile_commons",
                   "minecraft": None}
BLOCKS = (("exile_commons", ("charter", "town_ledger", "market_stall", "trade_post")),
          ("exile_core", ("cooks_table", "work_crate", "storehouse_controller", "arrow_turret", "coin_turret",
                          "fire_control", "arrow_rack", "ammo_crate", "munitions_rack", "breaker", "electric_heater",
                          "vent_cap")))
COLUMNS, SPACING = 4, 2.0  # metres between block centres


def parts(space: str, block: str) -> list[Path]:
    return sorted((ROOTS[space] / "models/block/works").glob(f"{block}_*.json"))


def collection():
    import bpy
    col = bpy.data.collections.get(COLLECTION)
    if col is None:
        col = bpy.data.collections.new(COLLECTION)
        bpy.context.scene.collection.children.link(col)
    for obj in list(col.objects):  # this collection's own objects only
        data = obj.data
        bpy.data.objects.remove(obj)
        if data is not None and data.users == 0:
            bpy.data.meshes.remove(data)
    return col


def main() -> dict[str, int]:
    import bpy
    col = collection()
    every = [(space, block) for space, blocks in BLOCKS for block in blocks]
    rows = (len(every) + COLUMNS - 1) // COLUMNS
    made = {}
    for i, (space, block) in enumerate(every):
        x = (i % COLUMNS - (COLUMNS - 1) / 2) * SPACING
        y = ((rows - 1) / 2 - i // COLUMNS) * SPACING
        holder = bpy.data.objects.new(f"works:{block}", None)
        holder.empty_display_size = 0.25
        holder.location = (x, y, 0)
        holder.rotation_euler = (0, 0, math.pi)  # a block faces north (+y here); turned to Blender's front (-y)
        col.objects.link(holder)
        still = bm.build(block, bm.load(f"{space}:block/{block}", ROOTS), ROOTS, col)
        still.parent = holder
        for path in parts(space, block):
            part = bm.build(f"{block}.{path.stem[len(block) + 1:]}", bm.load(path, ROOTS), ROOTS, col)
            part.parent = holder
        made[block] = 1 + len(parts(space, block))
    return made


if __name__ == "__main__":
    print(main())
