#!/usr/bin/env python3
"""Vanilla family, Wave 2: the minecraft: recipes and tags written by hand rather than from loot.
Run from the repo root: python3 tools/progression/generators/vanilla/vanilla_recipes.py
Writes into datapacks/exile-progression/data/minecraft/{recipe,tags}/. Reads the content index for the tag unions."""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. A run on 30 Nov changed 11 files (961+/29- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/vanilla/vanilla_recipes.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import glob, json, os

ROOT = "."
IDX = _IDX + "/"
DP = os.path.join(ROOT, "datapacks/exile-progression/data/minecraft")
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
NOTE = "Vanilla family (docs/progression/families/vanilla.md): "


def write(rel, obj):
    p = os.path.join(DP, rel + ".json")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def off(rel, why):
    write("recipe/" + rel, {"_comment": NOTE + why, **OFF})


# --- recipes that leaked cut items (check_holes cut-made) ---
off("brewing_stand", "the brewing stand is cut (flasks at the alchemy bench). Exile Core's data disables it too; this copy keeps the data pack whole on its own.")
off("gyrofuge_panel", "Complicated Bees' recipe in the minecraft namespace; nature cuts the gyrofuge panel.")
off("netherite_drill_smithing", "Create Ore Excavation's recipe in the minecraft namespace; materials cuts its drills.")
off("pumpkin_pie", "the crust-less pie is gone; Farmer's Delight's pie with a crust is the one (food family).")
off("hopper_minecart", "placed hoppers move nothing (Exile Core), so the hopper cart is cut; Create's chutes and funnels move items (#959).")

# --- recipes that needed cut items (check_holes cut-used) ---
for stick, x in (("carrot_on_a_stick", "minecraft:carrot"), ("warped_fungus_on_a_stick", "minecraft:warped_fungus")):
    write("recipe/" + stick, {"_comment": NOTE + "the vanilla fishing rod is cut; any rod in #c:tools/fishing_rod (Tinkers' rod) works.",
          "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["# ", " X"],
          "key": {"#": {"tag": "c:tools/fishing_rod"}, "X": {"item": x}}, "result": {"id": "minecraft:" + stick, "count": 1}})
for metal, armor, kinds in (("gold", "minecraft:golden_horse_armor", (("smelting", 200), ("blasting", 100))),
                            ("iron", "minecraft:iron_horse_armor", (("smelting", 200), ("blasting", 100)))):
    for kind, t in kinds:
        write(f"recipe/{metal}_nugget_from_{kind}", {"_comment": NOTE + "vanilla tools and armor are cut, so only horse armor (still found as loot) melts down.",
              "type": "minecraft:" + kind, "category": "misc", "cookingtime": t, "experience": 0.1,
              "ingredient": {"item": armor}, "result": {"id": f"minecraft:{metal}_nugget"}})
write("recipe/candle", {"_comment": NOTE + "any wax (#c:wax: honeycomb or Complicated Bees' beeswax), nature family's request.",
      "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["S", "H"],
      "key": {"H": {"tag": "c:wax"}, "S": {"tag": "c:strings"}}, "result": {"id": "minecraft:candle", "count": 1}})

# --- tags ---
T = {}
for f in glob.glob(IDX + "*.json"):
    def walk(d):
        for t, v in d.get("tags", {}).items():
            T.setdefault(t, []).append(v)
        for s in d.get("jarjar", {}).values():
            walk(s)
    try:
        walk(json.load(open(f)))
    except Exception:
        pass


def union(tag, drop):
    out, seen = [], set()
    for vs in T.get(tag, []):
        for v in vs:
            i = v if isinstance(v, str) else v.get("id")
            if i in drop or i in seen:
                continue
            seen.add(i)
            req = isinstance(v, str) and (i.startswith("minecraft:") or i.startswith("#minecraft:"))
            out.append(i if req else {"id": i, "required": False})
    return out


MEND = {"minecraft:mending", "apothic_enchanting:life_mending", "apothic_spawners:capturing",
        # no Tinkers crystal and no gear of their own left (#2613; ledger gear.csv)
        "apothic_enchanting:chromatic", "apothic_enchanting:growth_serum", "apothic_enchanting:shield_bash",
        "minecraft:binding_curse", "minecraft:vanishing_curse", "minecraft:wind_burst", "create:capacity",
        "create:potato_recovery"}
for t in ("non_treasure", "on_random_loot", "tradeable", "treasure", "in_enchanting_table", "on_traded_equipment", "on_mob_spawn_equipment"):
    full = "minecraft:enchantment/" + t
    vals = union(full, MEND)
    write("tags/enchantment/" + t, {"_comment": NOTE + "no Mending, Life Mending or Capturing from any table, loot, trade or mob (gear family), nor the enchantments cut for want of a Tinkers crystal (#2613: Chromatic, Growth Serum, Shield Bash, the two curses, Wind Burst, Create's Capacity and Potato Recovery). Every jar's members otherwise.", "replace": True, "values": vals})

write("tags/worldgen/world_preset/normal", {"_comment": NOTE + "vanilla's presets only; drops Create Aeronautics' test presets simulated:airship_ready and simulated:end_sea, and Bits 'n' Bobs' ponderous_planes (vehicles family).",
      "replace": True, "values": ["minecraft:normal", "minecraft:flat", "minecraft:large_biomes", "minecraft:amplified", "minecraft:single_biome_surface"]})
print("ok")
