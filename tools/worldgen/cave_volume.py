#!/usr/bin/env python3
"""Report requested biomes in a full world-map export's underground biome bands.

Usage: python3 tools/worldgen/cave_volume.py EXPORT [BIOME ...]
Defaults to the fifteen cave biomes in #1669.
Exit 1 if any requested biome has no samples. Counts are samples, not carved cave volume.
"""
import argparse
import json
from collections import Counter
from pathlib import Path

from biome_audit import VOID, grid

# Terralith 2.6.2's data/terralith/tags/worldgen/biome/caves.json; the four
# Exile biomes are planned, so a missing row is a failure until implemented.
TERRALITH = ("andesite_caves", "deep_caves", "diorite_caves", "frostfire_caves",
             "fungal_caves", "granite_caves", "infested_caves", "mantle_caves",
             "thermal_caves", "tuff_caves", "underground_jungle")
DEFAULTS = tuple(f"exile_wilderness:{name}_caves" for name in ("rime", "selenite", "guano", "brine", "larvikite", "marble")) + tuple(f"terralith:cave/{name}" for name in TERRALITH)


def count_bands(export, requested):
    volume = export.get("volume")
    if not volume:
        raise ValueError("export has no volume; use a full worldmap export, not quick")
    size, bands = volume["size"], volume["bands"]
    values = grid(volume["biome"], "H")
    if len(values) != size * size * bands:
        raise ValueError("volume biome grid length does not match its dimensions")
    ids = [item["id"] for item in export["biomes"]]
    counts = {name: Counter() for name in requested}
    for index, value in enumerate(values):
        if value == VOID:
            continue
        if value >= len(ids):
            raise ValueError(f"unknown biome index {value}")
        name = ids[value]
        if name in counts:
            band = index % bands
            y = volume["minY"] + band * volume["bandHeight"] + volume["bandHeight"] // 2
            counts[name][y] += 1
    return counts


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("export", type=Path)
    parser.add_argument("biomes", nargs="*", help="biome IDs; default is the #1669 set")
    args = parser.parse_args()
    try:
        counts = count_bands(json.loads(args.export.read_text()), args.biomes or DEFAULTS)
    except (ValueError, KeyError, OSError) as exc:
        parser.error(str(exc))
    for name, bands in counts.items():
        detail = ", ".join(f"y={y}: {n}" for y, n in sorted(bands.items())) or "MISSING"
        print(f"{name}: {detail}")
    return int(any(not bands for bands in counts.values()))


if __name__ == "__main__":
    raise SystemExit(main())
