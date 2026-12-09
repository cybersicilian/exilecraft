#!/usr/bin/env python3
"""Tide's crate and treasure loot under the vanilla family's loot rules (#354).

Each of Tide's own tables (mods/tide/src/generated-1.21.1/resources/data/tide/loot_table/) gets an act from where it is
fished (depth and medium), then the vanilla family's rewrite (tools/progression/generators/vanilla/vanilla_loot.py):
vanilla gear becomes Tinkers casts, enchanted books plain books, emeralds coins, out-of-act materials this act's.
Crates and the fishing boat, which are chests, also get the act's money pools (paid by worth). Fishy notes are cut (ledger fishing.csv),
so they leave the crates. Tables that come out unchanged are not written.

Also writes the Welkin's sky crate (#2189), which Tide has none of: a crate (data/tide/fishing/crates/sky.json) that
comes up from the sky water (tools/fishing/frontier_waters.json "sky"), and its table: Tide's fresh-water crate at
the sky act, plus a pool of the islands' own goods.

Regional crates (#1182): Tide's surface fresh-water crate also rolls one pool for the Frontier fishing region it is
fished in (the biome tags exile_frontier:fishing/<region>, tools/fishing/frontier_waters.json), by a location check
on the hook: that region's crop seeds, tree seeds, a dye of its flowers and, rarely, a wild bird's egg (a specimen
to hatch). A crate from a river or a biome in no region rolls none of them.

Writes datapacks/exile-progression/data/tide/loot_table/. Run from anywhere: python3 tools/fishing/tide_loot.py
"""
import copy
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/progression/generators/vanilla"))
import vanilla_loot as rules  # noqa: E402  (the vanilla family's rules: fix_table, coin_pools)

SRC = ROOT / "mods/tide/src/generated-1.21.1/resources/data/tide/loot_table"
OUT = ROOT / "datapacks/exile-progression/data/tide/loot_table"
CUT = {"tide:fishy_note"}
RENAME = {"minecraft:deepslate_emerald_ore": "minecraft:emerald_block"}  # emerald ore is never placed: a coin jackpot

# Act of each table: the later of where it is fished and the act at which the Fishing level its medium needs is the
# default (docs/progression/families/fishing.md, "Fish and acts"). Surface fresh water is the river (act 0); the sea's
# surface, the caves above deepslate, villages and boats are act 1, as vanilla's fishing treasure, mineshafts and
# shipwrecks (crates are not fish, so the sea's Fishing 30 does not gate them); below y 0 is act 2 (gold, amethyst);
# structures take their structure's act (desert well, monument, trial chambers 3); the End is act 8. Lava needs
# Fishing 60 (the medium gate), act 8, so every lava table, and the Nether's (whose fishing is lava), is act 8.
ACT = {
    "chests/crates/surface_freshwater": 0,
    "chests/crates/surface_saltwater": 1,
    "chests/crates/underground": 1,
    "chests/crates/deep": 2,
    "chests/crates/surface_lava": 8,
    "chests/crates/underground_lava": 8,
    "chests/crates/deep_lava": 8,
    "chests/crates/nether": 8,
    "chests/crates/end": 8,
    "chests/fishing_boat": 1,
    "gameplay/fishing/bonus_village": 1,
    "gameplay/fishing/bonus_gold": 2,
    "gameplay/fishing/junk_underground": 1,
    "gameplay/fishing/treasure_underground": 1,
    "gameplay/fishing/junk_lava": 8,
    "gameplay/fishing/treasure_nether": 8,
    "gameplay/fishing/desert_well": 3,
    "gameplay/fishing/ocean_monument": 3,
    "gameplay/fishing/trial_chamber": 3,
    "gameplay/fishing/sunflower_rod": 0,
}


CRATES = ROOT / "datapacks/exile-progression/data/tide/fishing/crates"
SKY_ACT = 2  # the Welkin opens at Act 2; a crate is not a fish, so the sky water's Fishing 20 does not gate it
SKY_GOODS = [  # (item, weight, min, max): the Welkin islands' wild crops and their seeds (docs/sky-life.md)
    ("exile_wilderness:cloudcotton_boll", 40, 1, 4),
    ("exile_wilderness:sunmelon_slice", 30, 1, 3),
    ("exile_wilderness:cloudcotton_seeds", 15, 1, 2),
    ("exile_wilderness:sunmelon_seeds", 15, 1, 2),
]


FRESH = "chests/crates/surface_freshwater"
# region -> [(item, weight, min, max)]: crop seeds, tree seeds (Dynamic Trees, as the trees drop them), a dye, an egg
REGION_GOODS = {
    "temperate": [("minecraft:beetroot_seeds", 25, 1, 3), ("dynamictrees:oak_seed", 20, 1, 2), ("dynamictrees:birch_seed", 15, 1, 2),
                  ("minecraft:red_dye", 15, 1, 3), ("exile_core:cardinal_egg", 4, 1, 1)],
    "boreal": [("minecraft:sweet_berries", 25, 1, 3), ("dynamictrees:spruce_seed", 20, 1, 2), ("dtterralith:larch_seed", 15, 1, 2),
               ("minecraft:white_dye", 15, 1, 3), ("exile_core:raven_egg", 4, 1, 1)],
    "frozen": [("minecraft:sweet_berries", 20, 1, 2), ("dtterralith:dwarf_spruce_seed", 20, 1, 2), ("dynamictrees:spruce_seed", 15, 1, 2),
               ("minecraft:light_blue_dye", 15, 1, 3), ("exile_core:shima_enaga_egg", 4, 1, 1)],
    "upland": [("minecraft:potato", 25, 1, 3), ("dtterralith:blue_pine_seed", 20, 1, 2), ("dynamictrees:spruce_seed", 15, 1, 2),
               ("minecraft:purple_dye", 15, 1, 3), ("exile_core:bald_eagle_egg", 4, 1, 1)],
    "redwood": [("minecraft:sweet_berries", 20, 1, 3), ("exile_core:redwood_seed", 25, 1, 2), ("dynamictrees:spruce_seed", 10, 1, 2),
                ("minecraft:green_dye", 15, 1, 3), ("exile_core:woodpecker_egg", 4, 1, 1)],
    "warm": [("minecraft:melon_seeds", 25, 1, 3), ("dynamictrees:acacia_seed", 20, 1, 2), ("dtterralith:lush_acacia_seed", 10, 1, 2),
             ("minecraft:orange_dye", 15, 1, 3), ("exile_core:vulture_egg", 4, 1, 1)],
    "arid": [("minecraft:cactus", 25, 1, 2), ("dtterralith:oasis_seed", 15, 1, 2), ("dynamictrees:acacia_seed", 10, 1, 2),
             ("minecraft:yellow_dye", 15, 1, 3), ("exile_core:roadrunner_egg", 4, 1, 1)],
    "wet": [("minecraft:cocoa_beans", 25, 1, 3), ("dynamictrees:jungle_seed", 15, 1, 2), ("dynamictrees:mangrove_seed", 15, 1, 2),
            ("minecraft:magenta_dye", 15, 1, 3), ("exile_core:heron_egg", 4, 1, 1)],
}


def region_pools():
    """One pool per fishing region, rolled only when the hook is in that region's biomes."""
    regions = json.loads((ROOT / "tools/fishing/frontier_waters.json").read_text())["regions"]
    if set(regions) != set(REGION_GOODS):
        sys.exit(f"tide_loot.py: REGION_GOODS must name every region of frontier_waters.json: {sorted(regions)}")
    pools = []
    for region, goods in REGION_GOODS.items():
        pools.append({
            "rolls": {"type": "minecraft:uniform", "min": 1, "max": 2},
            "conditions": [{"condition": "minecraft:location_check",
                            "predicate": {"biomes": f"#exile_frontier:fishing/{region}"}}],
            "entries": [{"type": "minecraft:item", "name": item, "weight": w,
                         "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]}
                        for item, w, lo, hi in goods]})
    return pools


def sky_crate():
    """The sky crate's Tide crate entry and loot table, from Tide's fresh-water crate."""
    spec = json.loads((ROOT / "tools/fishing/frontier_waters.json").read_text())["sky"]
    base = json.loads((SRC / "chests/crates/surface_freshwater.json").read_text())
    table = drop_cut(rules.fix_table(rename(copy.deepcopy(base)), SKY_ACT))
    goods = [{"type": "minecraft:item", "name": item, "weight": w,
              "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]}
             for item, w, lo, hi in SKY_GOODS]
    table["pools"] = table.get("pools", []) + [{"rolls": {"type": "minecraft:uniform", "min": 1, "max": 2}, "entries": goods}]
    table["pools"] += rules.coin_pools(SKY_ACT)
    note = (f"Fishing family (docs/progression/families/fishing.md, #2189): the Welkin's sky crate, act {SKY_ACT}. Tide's "
            "fresh-water crate under the vanilla family's loot rules, plus the islands' goods. Generated by tools/fishing/tide_loot.py.")
    crate = {"_comment": "The sky crate (#2189): from water on the Welkin's island biomes. Generated by tools/fishing/tide_loot.py.",
             "block": {"type": "minecraft:simple_state_provider",
                       "state": {"Name": "tide:wooden_crate", "Properties": {"facing": "north", "open": "false"}}},
             "conditions": [{"type": "tide:fluid", "fluid": "water"},
                            {"type": "tide:dimension", "dimensions": [spec["dimension"]]},
                            {"type": "tide:found_in", "biomes": [spec["biomes"]]}],
             "loot_table": "tide:chests/crates/sky", "weight": 1.0}
    return crate, {"_comment": note, **table}


def drop_cut(table):
    for pool in table.get("pools", []):
        pool["entries"] = [e for e in pool["entries"] if e.get("name") not in CUT]
    table["pools"] = [p for p in table.get("pools", []) if p["entries"]]
    return table


def rename(o):
    if isinstance(o, dict):
        if o.get("type") == "minecraft:item" and o.get("name") in RENAME:
            o["name"] = RENAME[o["name"]]
        for v in o.values():
            rename(v)
    elif isinstance(o, list):
        for v in o:
            rename(v)
    return o


def rewrite(path, table):
    act = ACT[path]
    new = drop_cut(rules.fix_table(rename(copy.deepcopy(table)), act))
    if path.startswith("chests/"):
        new["pools"] = new.get("pools", []) + rules.coin_pools(act)
    if new == table:
        return None
    note = (f"Fishing family (docs/progression/families/fishing.md, #354): act {act}. Tide's table under the vanilla "
            "family's loot rules: no vanilla gear (Tinkers casts), no enchanted books, no emeralds (coins); "
            "out-of-act materials swapped for this act's. Generated by tools/fishing/tide_loot.py.")
    return {"_comment": note, **new}


def main():
    tables = {str(f.relative_to(SRC).with_suffix("")): f for f in SRC.glob("**/*.json")}
    tables = {k: v for k, v in tables.items() if not k.startswith(("blocks/", "entities/"))}
    missing = tables.keys() - ACT.keys()
    if missing:
        sys.exit(f"tide_loot.py: no act for {sorted(missing)}; add them to ACT")
    written = 0
    for path, src in sorted(tables.items()):
        out = rewrite(path, json.loads(src.read_text()))
        if out is None:
            continue
        if path == FRESH:
            out["pools"] += region_pools()
            out["_comment"] += " Plus one pool for the fishing region it is fished in (#1182)."
        dest = OUT / f"{path}.json"
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_text(json.dumps(out, indent=2) + "\n")
        written += 1
    crate, table = sky_crate()
    for dest, obj in ((CRATES / "sky.json", crate), (OUT / "chests/crates/sky.json", table)):
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_text(json.dumps(obj, indent=2) + "\n")
    print(f"tide loot: {written} tables written, sky crate, {rules.STATS}")


if __name__ == "__main__":
    main()
