#!/usr/bin/env python3
"""Every road surface the road tamper or a town lays must chart in Via Romana (#1465).

    python3 tools/progression/check_road_surfaces.py

Reads the shared surface table (`mods/*/src/main/resources/data/*/exile/road_surfaces/*.json`: `bare`, `surfaces`) and
`pack/config/via_romana.json`. A road is a Via Romana path block when its id is in `path_block_ids` or contains one of
`path_block_strings` unless excluded by `block_string_blacklist`. Both string lists match substrings. Also checks that each modded road block is a block the pack
knows (Exile Core's makeup table lists every item and block of the pack's jars). Exits 1 on any miss.
"""
from __future__ import annotations

import glob
import json
import os
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
CONFIG = os.path.join(ROOT, "pack", "config", "via_romana.json")
MAKEUP = os.path.join(ROOT, "mods", "exile-core", "src", "main", "resources", "assets", "exile_core", "makeup.json")
TABLES = os.path.join(ROOT, "mods", "*", "src", "main", "resources", "data", "*", "exile", "road_surfaces", "*.json")


def roads(paths: list[str]) -> dict[str, str]:
    """Road block id -> where it comes from (table file and the material that makes it)."""
    out: dict[str, str] = {}
    for path in paths:
        with open(path) as f:
            table = json.load(f)
        rel = os.path.relpath(path, ROOT)
        for grade, material in table.get("grades", {}).items():
            if grade not in {"gravel", "paved", "flagstone"} or material not in table.get("surfaces", {}):
                raise ValueError(f"{rel}: invalid road grade or missing material {grade} -> {material}")
        if "bare" in table:
            out[table["bare"]] = f"{rel}: bare"
        for material, road in table.get("surfaces", {}).items():
            if not material.startswith("_"):
                out[road] = f"{rel}: {material}"
    return out


def charts(block: str, ids: set[str], strings: list[str], blacklist=()) -> bool:
    if any(s and s.lower() in block for s in blacklist):
        return False
    return block in ids or any(s and s.lower() in block for s in strings)


def main() -> int:
    tables = sorted(glob.glob(TABLES))
    if not tables:
        print("no road surface table found", file=sys.stderr)
        return 1
    with open(CONFIG) as f:
        config = json.load(f)
    ids, strings = set(config.get("path_block_ids", [])), list(config.get("path_block_strings", []))
    known: set[str] = set()
    if os.path.exists(MAKEUP):
        with open(MAKEUP) as f:
            known = set(json.load(f).get("items", {}))
    found = roads(tables)
    bad = 0
    blacklist = config.get("block_string_blacklist", [])
    if config.get("fast_movement_speed") != 0:
        print("Via Romana node speed must be zero: the ground supplies the movement modifier")
        bad += 1
    for block in ("spruce_planks", "dirt_path", "stone_bricks", "cobblestone"):
        found.setdefault("minecraft:" + block, "bridge or road")
    for block in ("mcwbridges:oak_log_bridge_middle", "mcwbridges:oak_log_bridge_stair",
                  "mcwbridges:balustrade_bricks_bridge"):
        found.setdefault(block, "bridge deck or stair")
    for block in ("minecraft:white_carpet", "minecraft:oak_log", "minecraft:polished_blackstone_button",
                  "minecraft:polished_blackstone_pressure_plate", "minecraft:stone_brick_wall", "minecraft:white_wool",
                  "minecraft:rail", "chipped:button_mud_bricks", "immersiveengineering:wall_concrete",
                  "amendments:carpet_slab", "mcwbridges:oak_rail_bridge", "mcwbridges:bridge_lantern",
                  "mcwbridges:brick_bridge_pier"):
        if charts(block, ids, strings, blacklist):
            print(f"{block} unexpectedly matches the generated road tag")
            bad += 1
    for block, source in sorted(found.items()):
        if not charts(block, ids, strings, blacklist):
            print(f"{block} ({source}) is not a Via Romana path block: add it to path_block_ids in pack/config/via_romana.json")
            bad += 1
        if known and not block.startswith("minecraft:") and block not in known:
            print(f"{block} ({source}) is no block the pack knows (makeup.json)")
            bad += 1
    print(f"{len(found)} road surfaces, {bad} problems")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
