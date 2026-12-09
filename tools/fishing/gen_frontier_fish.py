#!/usr/bin/env python3
"""Exile Frontier's per-biome fish on the Tide engine (#351), from tools/fishing/frontier_waters.json.

Writes, under mods/exile-frontier/src/main/resources/data/:
  exile_frontier/tags/worldgen/biome/fishing/<region>.json  one biome tag per fresh-water region
  tide/fishing/fish/<folder>/<fish>.json                     Tide's fish file with its biomes set to its regions
  exile_frontier/neoforge/biome_modifier/fresh_spawns/<fish>.json
                                                             Tide's river spawn entry, added to the land biomes too
The table's "sky" fish (#2189) are copied with their place set to the Welkin's island biomes, any depth.
'river' is a river biome or big water: Exile Wilderness's planned rivers and lakes run through land biomes, so a fish
of the river also bites where at least BIG_WATER's blocks of water lie round the hook (a wide river, a lake).
Fresh spawns: Tide spawns its river fish in #minecraft:is_river only; our streams and lakes lie in land biomes, so each
of those entries is added to every overworld biome that is not water or salt water. Each fish's own conditions (and
Tide's fork change 16, surface water above sea level) still decide where it actually spawns.
Tide ranks its own files below any other mod's at the same id (FORK.md, change 3), so Frontier's copies win.
Checks that every land biome of the rings is in exactly one region. Run from anywhere after taking a new Tide release:
python3 tools/fishing/gen_frontier_fish.py
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
TABLE = ROOT / "tools/fishing/frontier_waters.json"
RINGS = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/overworld.json"
TIDE_FISH = ROOT / "mods/tide/src/generated-1.21.1/resources/data/tide/fishing/fish"
OUT = ROOT / "mods/exile-frontier/src/main/resources/data"
TIDE_SPAWNS = ROOT / "mods/tide/src/generated-1.21.1/neoforge-resources/data/tide/neoforge/biome_modifier"
RIVER = "#minecraft:is_river"
# A wide river or a lake: this many water blocks in the 13 x 13 x 5 round the hook (845 at most). An 8-wide, 3-deep
# stream holds about 300 there, an 18-wide river 5 deep about 800.
BIG_WATER = {"type": "tide:fluid_volume", "min": 500, "radius": 6, "depth": 5}
# Land biomes: the overworld less Tide's water biomes (rivers, oceans) and its salt water (beaches, shores).
LAND = {"type": "neoforge:and", "values": ["#minecraft:is_overworld",
                                           {"type": "neoforge:not", "value": "#tide:water_biomes"},
                                           {"type": "neoforge:not", "value": "#tide:is_saltwater"}]}


def ring_biomes():
    rings = json.loads(RINGS.read_text())["rings"]
    return {b for ring in rings for key in ("land", "mountain") for b in ring.get(key, []) if not b.startswith("#")}


def check(regions):
    seen = {}
    for region, biomes in regions.items():
        for b in biomes:
            if b in seen:
                sys.exit(f"{b} is in both {seen[b]} and {region}")
            seen[b] = region
    missing = ring_biomes() - seen.keys()
    if missing:
        sys.exit(f"ring biomes in no fishing region: {sorted(missing)}")


def tide_file(fish):
    name = fish.split(":")[1]
    hits = list(TIDE_FISH.glob(f"*/{name}.json"))
    if len(hits) != 1:
        sys.exit(f"{fish}: expected one Tide fish file, found {hits}")
    return hits[0]


def regional(data, regions):
    biomes = [RIVER if r == "river" else f"#exile_frontier:fishing/{r}" for r in regions]
    place = {"type": "tide:found_in", "biomes": biomes}
    if "river" in regions:
        place = {"type": "tide:either", "a": place, "b": BIG_WATER}
    conds = [c for c in data["conditions"] if c["type"] != "tide:found_in"]
    # Cheap conditions first: the volume count reads up to 845 blocks, so it goes last.
    data["conditions"] = conds + [place]
    return data


def fresh_spawns():
    """Tide's #minecraft:is_river spawn entries, added to the land biomes (see the module notes)."""
    out = OUT / "exile_frontier/neoforge/biome_modifier/fresh_spawns"
    if out.exists():
        for old in out.glob("*.json"):
            old.unlink()
    n = 0
    for f in sorted(TIDE_SPAWNS.glob("add_*_spawns.json")):
        mod = json.loads(f.read_text())
        if mod.get("biomes") != RIVER:
            continue
        fish = mod["spawners"]["type"].split(":")[1]
        write(out / f"{fish}.json", {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "tide"}],
                                     "type": "neoforge:add_spawns", "biomes": LAND, "spawners": mod["spawners"]})
        n += 1
    return n


# Conditions that say where in the overworld a fish bites; a sky fish drops them for the Welkin's islands.
PLACE = {"tide:found_in", "tide:found_in_structures", "tide:below", "tide:above", "tide:depth_range", "tide:dimension"}


def sky(data, spec):
    conds = [c for c in data["conditions"] if c["type"] not in PLACE]
    data["conditions"] = [{"type": "tide:found_in", "biomes": [spec["biomes"]]},
                          {"type": "tide:dimension", "dimensions": [spec["dimension"]]}] + conds
    data.get("journal_profile", {}).pop("location", None)
    return data


def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n")


def main():
    table = json.loads(TABLE.read_text())
    regions, fish = table["regions"], table["fish"]
    check(regions)
    unknown = {r for rs in fish.values() for r in rs} - regions.keys() - {"river"}
    if unknown:
        sys.exit(f"unknown regions: {sorted(unknown)}")
    for region, biomes in regions.items():
        write(OUT / f"exile_frontier/tags/worldgen/biome/fishing/{region}.json",
              {"replace": False, "values": [{"id": b, "required": False} for b in biomes]})
    for f, rs in fish.items():
        src = tide_file(f)
        write(OUT / "tide/fishing/fish" / src.parent.name / src.name, regional(json.loads(src.read_text()), rs))
    spec = table.get("sky", {"fish": []})
    for f in spec["fish"]:
        if f in fish:
            sys.exit(f"{f} is both a regional and a sky fish")
        src = tide_file(f)
        write(OUT / "tide/fishing/fish" / src.parent.name / src.name, sky(json.loads(src.read_text()), spec))
    spawns = fresh_spawns()
    print(f"frontier fish: {len(regions)} regions, {len(fish)} regional fish, {len(spec['fish'])} sky fish, "
          f"{spawns} fresh spawns")


if __name__ == "__main__":
    main()
