#!/usr/bin/env python3
"""Fit The Lost Castle (Act 7, the End's herald) and the Ribbits' swamp villages (Act 1) into the act rings (#591).

    python3 tools/progression/generators/bosses/fit_structure_mods.py --index DIR

DIR is a content index (tools/progression/index_pack.sh). Writes, under datapacks/exile-progression/data/:
  - every chest table of both mods, rewritten by gen_loot.py's structure rules for its act (no vanilla gear,
    emeralds to the act's coin, no XP bottles, enchantments stripped, later-act items to the act's materials);
  - the Lost Castle's herald pool: Eyes of Ender and pearls in its throne and treasure chests, the first sign that
    the stronghold's portal leads somewhere (the End opens at Act 8);
  - the Lost Castle's biomes (replace: the Outlands ring's land, so it stands only at 7,800 to 10,000 blocks, inside
    the border) and a tighter spread (160 chunks, 80 apart; the mod's 300 apart would put one or none inside).
Prints what changed in each table, and lists every file in fit_structure_mods.json beside this file.
"""
import glob, json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
sys.path.insert(0, HERE)
import gen_loot as G  # noqa: E402  (rules only)

DP = os.path.join(ROOT, "datapacks/exile-progression/data")
REPORT = os.path.join(HERE, "fit_structure_mods.json")
ACTS = {"tlc": 7, "ribbits": 1}
JARS = {"tlc": "tlc-", "ribbits": "ribbits-"}
# the Outlands ring's land and mountain biomes (mods/exile-wilderness/.../rings/overworld.json) where a castle can
# stand; amethyst canyon is guaranteed there, the rest appear where the climate map puts them
CASTLE_BIOMES = ["terralith:amethyst_canyon", "terralith:cloud_forest", "terralith:haze_mountain",
                 "terralith:mirage_isles", "terralith:glacial_chasm", "terralith:alpha_islands"]
HERALD = {"rolls": 1, "entries": [
    {"type": "minecraft:item", "name": "minecraft:ender_eye", "weight": 3,
     "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}]},
    {"type": "minecraft:item", "name": "minecraft:ender_pearl", "weight": 2,
     "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 4}}]},
]}
WRITTEN = []


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    WRITTEN.append(os.path.relpath(path, ROOT))


def jar(idxdir, prefix):
    for f in glob.glob(os.path.join(idxdir, "*.json")):
        if os.path.basename(f).lower().startswith(prefix):
            return json.load(open(f))
    sys.exit(f"no {prefix}* jar in {idxdir}")


def main(argv):
    if "--index" not in argv:
        print(__doc__.strip().splitlines()[2].strip()); return 2
    idxdir = argv[argv.index("--index") + 1]
    for ns, prefix in JARS.items():
        d = jar(idxdir, prefix)
        for tid, tbl in sorted(d["loot_tables"].items()):
            if not tid.startswith(ns + ":chests/"):
                continue
            ctx = G.Ctx(ACTS[ns], tid)
            out = G.rewrite_table(tbl, ctx)
            if ns == "tlc" and tid.split("/")[-1] in ("throne", "treasure"):
                out.setdefault("pools", []).append(HERALD)
                ctx.changes.append("herald pool (Eyes of Ender, pearls)")
            write(os.path.join(DP, ns, "loot_table", tid.split(":", 1)[1] + ".json"), out)
            print(f"{tid} (act {ACTS[ns]}):", ", ".join(sorted(set(ctx.changes))) or "no change")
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
