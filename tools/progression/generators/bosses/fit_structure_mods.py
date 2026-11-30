#!/usr/bin/env python3
"""Fit The Lost Castle (Act 7, the End's herald) and the Ribbits' swamp villages (Act 1) into the act rings (#591).

    python3 tools/progression/generators/bosses/fit_structure_mods.py

Writes, under datapacks/exile-progression/data/:
  - the Lost Castle's biomes (replace: the Outlands ring's land, so it stands only at 7,800 to 10,000 blocks, inside
    the border) and a tighter spread (160 chunks, 80 apart; the mod's 300 apart would put one or none inside).
Lists every file in fit_structure_mods.json beside this file. Both mods' chest tables, with the Lost Castle's herald
pool (Eyes of Ender and pearls in its throne and treasure chests, the End's first sign), are structure_loot.py's now
(#726): it grades them by where they stand, and the herald is kept in structure_loot_bases/tlc/.
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))

DP = os.path.join(ROOT, "datapacks/exile-progression/data")
REPORT = os.path.join(HERE, "fit_structure_mods.json")
# the Outlands ring's land and mountain biomes (mods/exile-wilderness/.../rings/overworld.json) where a castle can
# stand; amethyst canyon is guaranteed there, the rest appear where the climate map puts them
CASTLE_BIOMES = ["terralith:amethyst_canyon", "terralith:cloud_forest", "terralith:haze_mountain",
                 "terralith:mirage_isles", "terralith:glacial_chasm", "terralith:alpha_islands"]
WRITTEN = []


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    WRITTEN.append(os.path.relpath(path, ROOT))


def main(argv):
    write(os.path.join(DP, "tlc/tags/worldgen/biome/has_structure/structure_lost_castle_biomes.json"),
          {"replace": True, "values": [{"id": b, "required": False} for b in CASTLE_BIOMES]})
    write(os.path.join(DP, "tlc/worldgen/structure_set/structure_lost_castle_set.json"), {
        "placement": {"type": "minecraft:random_spread", "salt": 1734426469, "spacing": 160, "separation": 80,
                      "exclusion_zone": {"chunk_count": 7, "other_set": "minecraft:villages"}},
        "structures": [{"structure": "tlc:lost_castle", "weight": 1}]})
    json.dump({"written": sorted(set(WRITTEN))}, open(REPORT, "w"), indent=1)
    print(f"{len(set(WRITTEN))} files; report {os.path.relpath(REPORT, ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
