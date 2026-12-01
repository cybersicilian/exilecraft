#!/usr/bin/env python3
# NOTE (2026-11-29): L_Ender's Cataclysm left the pack. This generator still emits its rows; do not rerun it
# until the boss-ladder rework replaces them. bosses.csv is now edited directly.
"""Bosses family: recipe removals and rewrites, and Cataclysm structure biome tags (ring placement)."""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. Cataclysm left the pack; it no longer runs.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/bosses/gen_recipes.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import json, os, copy
REPO = _REPO
DP = os.path.join(REPO, "datapacks/exile-progression/data")
IDX = _IDX
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
out = {"off": [], "new": [], "tag": []}

def W(path, obj):
    full = os.path.join(DP, path); os.makedirs(os.path.dirname(full), exist_ok=True)
    json.dump(obj, open(full, "w"), indent=2); open(full, "a").write("\n")

def load(j): return json.load(open(os.path.join(IDX, j)))
cata = load("L_Ender_s_Cataclysm_1.21.1-3.33.json")["recipes"]
mow = load("mowziesmobs-1.21.1-1.8.2.json")["recipes"]
ter = load("Terralith_1.21.1_v2.6.2_Neoforge.json")["recipes"]
inc = load("Incendium_1.21.x_v5.4.4.json")["recipes"]

import importlib.util, sys
spec = importlib.util.spec_from_file_location("g", os.path.join(os.path.dirname(os.path.abspath(__file__)), "gen_loot.py"))
g = importlib.util.module_from_spec(spec); spec.loader.exec_module(g)

def result_id(r):
    res = r.get("result") or {}
    return res.get("id") if isinstance(res, dict) else res

def off(rid):
    ns, p = rid.split(":", 1)
    W(f"{ns}/recipe/{p}.json", OFF); out["off"].append(rid)

def new(rid, obj):
    ns, p = rid.split(":", 1)
    W(f"{ns}/recipe/{p}.json", obj); out["new"].append(rid)

# ---- Cataclysm: gear, smithing templates, weapon fusion, gear smelting, merged metals
MERGED = {"black_steel_ingot", "black_steel_nugget", "black_steel_block", "ancient_metal_ingot", "ancient_metal_nugget", "ancient_metal_block"}
for rid, r in sorted(cata.items()):
    res = (result_id(r) or "").split(":")[-1]
    t = r.get("type", "")
    if res in g.CATA_GEAR or t.endswith("weapon_fusion") or t.endswith("smithing_transform") or res == "mechanical_fusion_anvil":
        off(rid)
    elif res in MERGED:
        off(rid)  # black steel -> steel, ancient metal -> bronze (merge rows; materials family tags them)

def swap(rid, repl, extra=None):
    r = copy.deepcopy(cata[rid])
    for k, v in r.get("key", {}).items():
        it = v.get("item")
        if it in repl: r["key"][k] = repl[it]
    if "ingredients" in r:
        r["ingredients"] = [repl.get(i.get("item"), i) if isinstance(i, dict) else i for i in r["ingredients"]]
    if extra: r.update(extra)
    new(rid, r)

T = lambda t: {"tag": t}
# Locator eyes: each needs the act material of the act before its boss (fight Act N with Act N-1's gear)
swap("cataclysm:desert_eye", {"minecraft:emerald": T("c:ingots/steel"), "minecraft:gold_ingot": T("c:ingots/gold")})       # Ancient Remnant, Act 5
swap("cataclysm:cursed_eye", {"minecraft:gold_ingot": T("c:ingots/steel")})                                                # Maledictus, Act 5
swap("cataclysm:monstrous_eye", {"minecraft:netherite_scrap": T("c:ingots/scorchsteel")})                                  # Netherite Monstrosity, Act 5
swap("cataclysm:storm_eye", {"minecraft:diamond": T("c:ingots/cobalt")})                                                   # Scylla, Act 6
swap("cataclysm:mech_eye", {"minecraft:iron_ingot": {"item": "minecraft:echo_shard"}})                                     # Harbinger, Act 7
swap("cataclysm:abyss_eye", {"minecraft:crying_obsidian": {"item": "cataclysm:witherite_ingot"}})                          # Leviathan, Act 8
# flame_eye (Ignis, Act 6: blaze, netherite scrap, soul sand = Act 5 materials) and void_eye (End blocks) already fit
for rid in ("cataclysm:abyssal_sacrifice2",):                                                # Leviathan's summon, Act 8
    swap(rid, {"cataclysm:athame": {"item": "cataclysm:lacrima"}, "minecraft:emerald_block": T("c:ingots/platinum"),
               "minecraft:diamond_block": T("c:storage_blocks/diamond"), "minecraft:iron_block": {"item": "cataclysm:witherite_ingot"},
               "minecraft:gold_block": T("c:storage_blocks/gold"), "minecraft:amethyst_block": {"item": "minecraft:amethyst_block"}})
swap("cataclysm:netherite_effigy", {"minecraft:gold_ingot": T("c:ingots/gold"), "minecraft:netherite_ingot": T("c:ingots/netherite")})
swap("cataclysm:belt_of_beginner", {"minecraft:iron_ingot": T("c:ingots/iron"), "minecraft:leather": T("c:leathers")})
swap("cataclysm:black_steel_fence", {"cataclysm:black_steel_block": T("c:storage_blocks/steel"), "cataclysm:black_steel_ingot": T("c:ingots/steel")})
swap("cataclysm:black_steel_wall", {"cataclysm:black_steel_block": T("c:storage_blocks/steel")})

# ---- Mowzie's: gear recipes and the grottol-to-diamond shortcut
for rid in ("mowziesmobs:blowgun", "mowziesmobs:dart", "mowziesmobs:spear", "mowziesmobs:naga_fang_dagger",
            "mowziesmobs:grottol_blast", "mowziesmobs:grottol_smelt", "mowziesmobs:thatch_block"):
    off(rid)
# ---- Terralith: alternate redstone recipes (wiring replaces redstone) and the slab-to-cobble shortcut
for rid in ter: off(rid)
# ---- Incendium: elytra upgrade (elytra is cut; wings are Exile Tinkers)
off("incendium:upgrade_elytra")

# ---- Wave 3 consolidation
# merged decor: the recipes that make the losers (block drops give the survivor: gen_loot DECOR_MERGE)
for rid, r in sorted(cata.items()):
    if (result_id(r) or "") in g.DECOR_MERGE:
        off(rid)
# coral fold: one route to the Leviathan's summon (Coral Chunk); Crystallized Coral and its fragments merge into it
off("cataclysm:abyssal_sacrifice")
new("cataclysm:crystallized_coral", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["##", "##"],
    "key": {"#": {"item": "cataclysm:crystallized_coral_fragments"}}, "result": {"id": "cataclysm:coral_chunk", "count": 1}})
new("cataclysm:coral_chunk_from_crystallized_coral", {"type": "minecraft:crafting_shapeless", "category": "misc",
    "ingredients": [{"item": "cataclysm:crystallized_coral"}], "result": {"id": "cataclysm:coral_chunk", "count": 1}})

# ---- Cataclysm structures into the act rings (docs/worldgen.md "The world in rings"; review in families/bosses.md)
BT = "cataclysm/tags/worldgen/biome/has_structure/"
def btag(name, values):
    W(BT + name + ".json", {"replace": True, "values": [{"id": v, "required": False} if not v.startswith("#") else v for v in values]})
    out["tag"].append("cataclysm:has_structure/" + name)
# Ancient Remnant + its desert set: Hardlands deserts (unlisted Terralith biomes start at the Hardlands ring)
btag("cursed_pyramid_biomes", ["terralith:ancient_sands", "terralith:desert_spires", "terralith:desert_canyon", "terralith:gravel_desert"])
# Maledictus: snowy plains already sits in the Hardlands ring; add the Hardlands snow biomes
btag("frosted_prison_biomes", ["minecraft:snowy_plains", "terralith:wintry_lowlands", "terralith:snowy_shield"])
# Harbinger: the Outlands ring (Act 7), not every cave in the world
btag("ancient_factory_biomes", ["terralith:volcanic_crater", "terralith:volcanic_peaks", "terralith:caldera", "terralith:yellowstone",
                                "terralith:haze_mountain", "terralith:glacial_chasm", "terralith:amethyst_canyon", "terralith:cloud_forest"])
# Ignis and the Monstrosity: Incendium's Nether keeps the vanilla biomes; add its own fire biomes
btag("burning_arena_biomes", ["minecraft:nether_wastes", "minecraft:basalt_deltas", "incendium:volcanic_deltas", "incendium:infernal_dunes"])
btag("soul_black_smith_biomes", ["minecraft:crimson_forest", "minecraft:nether_wastes", "minecraft:soul_sand_valley", "minecraft:warped_forest",
                                 "incendium:ash_barrens", "incendium:withered_forest", "incendium:weeping_valley"])

json.dump(out, open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "recipe_report.json"), "w"), indent=1)
print(len(out["off"]), "removed;", len(out["new"]), "rewritten;", len(out["tag"]), "tags")
