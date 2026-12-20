#!/usr/bin/env python3
"""Writes Exile Wilderness's gem pockets (#1513, docs/gemstones.md § Gem pockets) from docs/progression/gems.json.

Each gem with a `pocket` gets a configured feature of exile_wilderness:gem_pocket (GemPocketFeature: a lit vug in its
home's rock with Exile Core's crystal nests of that gem), a placed feature (rare: one try in RARITY chunks, at its
depth, in its biome, from its ring outward) and a NeoForge biome modifier adding it to its biome. A nest holds the
gem's rough: its first `rough` item, or else its Apotheosis gem uncut, never below the floor its rockhounding row
sets (Exile Core's specimens). A pocket whose gem the game lacks yet (a new kind whose gem data #1509 has not landed)
is skipped and listed; it joins when this is run again after the data lands. A pocket whose gem has a crystalback
(exile/gem_critters/gems.json, #1514) names it as `critter`, and one of that gem lives on the pocket's floor.

    python3 mods/exile-wilderness/tools/gen_gem_pockets.py           (write)
    python3 mods/exile-wilderness/tools/gen_gem_pockets.py --check   (fail when the written files are stale)
"""
import glob
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, "..", "..", ".."))
RES = os.path.join(HERE, "..", "src", "main", "resources", "data", "exile_wilderness")
ROSTER = os.path.join(ROOT, "docs", "progression", "gems.json")
SPECIMENS = os.path.join(ROOT, "mods", "*", "src", "main", "resources", "data", "*", "exile", "specimens", "*.json")
TINKERS_GEMS = os.path.join(ROOT, "mods", "exile-tinkers", "src", "main", "resources", "data", "exile_tinkers", "gems")
CRITTERS = os.path.join(RES, "exile", "gem_critters", "gems.json")
OUT = ("worldgen/configured_feature/gem_pocket", "worldgen/placed_feature/gem_pocket", "neoforge/biome_modifier/gem_pocket")

RARITY = 3                        # one try in this many chunks of the home: "about one pocket per few chunks"
RADIUS = (2, 3)                   # the hollow's radius: a small vug, a few blocks across
NESTS = (2, 4)                    # crystal nests on its walls
COVER = 8                         # ground over it: no pocket opens at the surface
ALWAYS = {"minecraft", "c", "exile_wilderness", "exile_core"}   # loaded whenever this is


def floors():
    """Each Apotheosis gem's purity floor, from the rockhounding rows that find it (Exile Core's specimens)."""
    out = {}
    for path in glob.glob(SPECIMENS):
        for key, row in json.load(open(path, encoding="utf-8")).items():
            if not key.startswith("_") and isinstance(row, dict) and row.get("gem"):
                out.setdefault(row["gem"], row.get("min_purity", "cracked"))
    return out


def gem_exists(gem):
    """Whether the game has this gem: Apotheosis's own, or an Exile Tinkers gem whose data has landed."""
    ns, path = gem.split(":", 1)
    return ns == "apotheosis" or (ns == "exile_tinkers" and os.path.exists(os.path.join(TINKERS_GEMS, path + ".json")))


def nest(g, floor_of):
    """What the pocket's nests hold, or None while the game lacks the gem."""
    if g["rough"]:
        return {"item": g["rough"][0]}
    if not gem_exists(g["gem"]):
        return None
    out = {"gem": g["gem"]}
    floor = floor_of.get(g["gem"], "cracked")
    if floor != "cracked":
        out["min_purity"] = floor
    return out


def needs(*ids):
    """The mod_loaded conditions for the namespaces these ids and tags come from."""
    mods = sorted({i.lstrip("#").split(":", 1)[0] for i in ids if i} - ALWAYS)
    return [{"type": "neoforge:mod_loaded", "modid": m} for m in mods]


def files(gems):
    """Every file to write, by path under the mod's data folder, and the pockets left waiting for their gem."""
    floor_of, out, waiting = floors(), {}, []
    critters = {k for k in json.load(open(CRITTERS, encoding="utf-8")) if not k.startswith("_")}
    for g in gems:
        p = g.get("pocket")
        if not p:
            continue
        held = nest(g, floor_of)
        if held is None:
            waiting.append(g["id"])
            continue
        name = g["id"]
        cond = needs(p["biome"], p["in"], p.get("lining"), held.get("item"), held.get("gem"))
        config = {"in": p["in"], "nest": held,
                  "radius": {"type": "minecraft:uniform", "min_inclusive": RADIUS[0], "max_inclusive": RADIUS[1]},
                  "nests": {"type": "minecraft:uniform", "min_inclusive": NESTS[0], "max_inclusive": NESTS[1]},
                  "cover": COVER}
        if name in critters:
            config["critter"] = name
        if p.get("lining"):
            config["lining"] = {"type": "minecraft:simple_state_provider", "state": {"Name": p["lining"]}}
        placement = [{"type": "minecraft:rarity_filter", "chance": RARITY}, {"type": "minecraft:in_square"},
                     {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
                      "min_inclusive": {"absolute": p["y"][0]}, "max_inclusive": {"absolute": p["y"][1]}}},
                     {"type": "minecraft:biome"}]
        if p.get("ring"):
            placement.append({"type": "exile_wilderness:ring", "from": p["ring"]})
        pre = {"neoforge:conditions": cond} if cond else {}
        out[f"{OUT[0]}/{name}.json"] = {**pre, "type": "exile_wilderness:gem_pocket", "config": config}
        out[f"{OUT[1]}/{name}.json"] = {**pre, "feature": f"exile_wilderness:gem_pocket/{name}", "placement": placement}
        out[f"{OUT[2]}/{name}.json"] = {**pre, "type": "neoforge:add_features", "biomes": p["biome"],
                                       "features": f"exile_wilderness:gem_pocket/{name}", "step": "underground_decoration"}
    return out, waiting


def text(obj):
    return json.dumps(obj, indent=2) + "\n"


def main(argv):
    gems = json.load(open(ROSTER, encoding="utf-8"))["gems"]
    want, waiting = files(gems)
    have = {os.path.relpath(f, RES).replace(os.sep, "/") for d in OUT for f in glob.glob(os.path.join(RES, d, "*.json"))}
    stale = sorted(p for p in want if not os.path.exists(os.path.join(RES, p))
                   or open(os.path.join(RES, p), encoding="utf-8").read() != text(want[p])) + sorted(have - set(want))
    if "--check" in argv:
        for p in stale:
            print(f"stale: {p} (run {os.path.relpath(__file__, ROOT)})")
        return 1 if stale else 0
    for p in have - set(want):
        os.remove(os.path.join(RES, p))
    for p, obj in want.items():
        os.makedirs(os.path.dirname(os.path.join(RES, p)), exist_ok=True)
        with open(os.path.join(RES, p), "w", encoding="utf-8") as f:
            f.write(text(obj))
    print(f"{len(want) // 3} gem pockets written; {len(waiting)} wait for their gem's data (#1509): {', '.join(waiting)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
