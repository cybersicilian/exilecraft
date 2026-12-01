"""Gear wave 2 data pack fixes (holes): run from datapacks/exile-progression/data after gen_gear.py."""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. A run on 30 Nov re-added 43 files recipe_rules.py folded.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/gear/wave2_datapack.py")
import glob, json, os
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
def w(rid, obj):
    ns, p = rid.split(":", 1)
    f = f"{ns}/recipe/{p}.json"
    os.makedirs(os.path.dirname(f), exist_ok=True)
    with open(f, "w") as h:
        json.dump(obj, h, indent=2); h.write("\n")
# cut-made and cut-used: recipes that make or melt/recycle cut items
OFF_IDS = """apotheosis:diamond_upgrade_smithing_template apotheosis:gold_upgrade_smithing_template apotheosis:iron_upgrade_smithing_template
tconstruct:common/firewood/nahuatl_fence tconstruct:common/firewood/nahuatl_slab tconstruct:common/firewood/nahuatl_stairs
tconstruct:smeltery/casting/slime/venom/bone
tconstruct:tables/recycling/twilightforest/arctic_boots tconstruct:tables/recycling/twilightforest/arctic_chestplate tconstruct:tables/recycling/twilightforest/arctic_helmet tconstruct:tables/recycling/twilightforest/arctic_leggings tconstruct:tables/recycling/twilightforest/naga_chestplate tconstruct:tables/recycling/twilightforest/naga_leggings
tconstruct:smeltery/melting/diamond/chestplate tconstruct:smeltery/melting/diamond/helmet tconstruct:smeltery/melting/metal/gold/chestplate tconstruct:smeltery/melting/metal/gold/helmet tconstruct:smeltery/melting/metal/iron/boots tconstruct:smeltery/melting/metal/iron/chain_boots tconstruct:smeltery/melting/metal/iron/chain_chestplate tconstruct:smeltery/melting/metal/iron/chain_helmet tconstruct:smeltery/melting/metal/iron/chain_leggings tconstruct:smeltery/melting/metal/iron/chestplate tconstruct:smeltery/melting/metal/iron/crossbow tconstruct:smeltery/melting/metal/iron/helmet tconstruct:smeltery/melting/metal/netherite/boots tconstruct:smeltery/melting/metal/netherite/chestplate tconstruct:smeltery/melting/metal/netherite/helmet
tconstruct:tables/recycling/bow tconstruct:tables/recycling/crossbow tconstruct:tables/recycling/fishing_rod tconstruct:tables/recycling/flint_and_steel tconstruct:tables/recycling/leather_boots tconstruct:tables/recycling/leather_chestplate tconstruct:tables/recycling/leather_helmet tconstruct:tables/recycling/leather_leggings tconstruct:tables/recycling/stone_axe tconstruct:tables/recycling/stone_shovel tconstruct:tables/recycling/stone_sword tconstruct:tables/recycling/turtle_helmet tconstruct:tables/recycling/wooden_axe tconstruct:tables/recycling/wooden_shovel tconstruct:tables/recycling/wooden_sword""".split()
for r in OFF_IDS:
    w(r, OFF)
# rewrites of recipes that needed cut gear
w("apotheosis:gem_cutting_table", {"type": "minecraft:crafting_shaped", "category": "misc", "group": "apotheosis",
  "key": {"G": {"item": "apotheosis:gem_dust"}, "H": {"item": "tconstruct:kama"}, "P": {"tag": "minecraft:planks"}, "S": {"item": "minecraft:smooth_stone"}},
  "pattern": ["SHS", "PGP", "P P"], "result": {"count": 1, "id": "apotheosis:gem_cutting_table"}})
w("apotheosis:salvaging_table", {"type": "minecraft:crafting_shaped", "category": "misc", "group": "apotheosis",
  "key": {"G": {"item": "apotheosis:gem_dust"}, "I": {"tag": "c:ingots/copper"}, "L": {"item": "minecraft:lava_bucket"}, "O": {"item": "tconstruct:small_axe_head"}, "R": {"item": "tconstruct:pick_head"}, "S": {"item": "minecraft:smithing_table"}},
  "pattern": ["III", "RSO", "GLG"], "result": {"count": 1, "id": "apotheosis:salvaging_table"}})
w("tconstruct:tools/modifiers/upgrade/lure", {"type": "tconstruct:modifier", "allow_crystal": True,
  "inputs": [{"item": "minecraft:spider_eye"}] * 3, "level": {"max": 3}, "result": "tconstruct:lure",
  "slots": {"upgrades": 1}, "tools": {"tag": "tconstruct:modifiable/fishing_rods"}})
# cast iron and amethyst bronze: explicit fluid ids and item results instead of tags
ITEMS = {"c:ingots/cast_iron": "tfmg:cast_iron_ingot", "c:nuggets/cast_iron": "tfmg:cast_iron_nugget", "c:storage_blocks/cast_iron": "tfmg:cast_iron_block"}
FLUIDS = {"c:molten_cast_iron": "createbigcannons:molten_cast_iron", "c:molten_iron": "tconstruct:molten_iron", "c:molten_amethyst_bronze": "tconstruct:molten_amethyst_bronze"}
files = (glob.glob("tconstruct/recipe/smeltery/*/metal/pig_iron/*.json") + glob.glob("tconstruct/recipe/smeltery/casting/metal/cast_iron/*.json")
         + glob.glob("tconstruct/recipe/tools/materials/*/pig_iron.json") + ["tconstruct/recipe/tools/modifiers/emerald_reinforcement.json"])
for f in files:
    j = json.load(open(f))
    if j.get("neoforge:conditions"):
        continue
    for k in ("fluid", "result"):
        v = j.get(k)
        if isinstance(v, dict) and v.get("tag") in FLUIDS:
            v["fluid"] = FLUIDS[v.pop("tag")]
        if k == "result" and isinstance(v, dict) and v.get("tag") in ITEMS:
            j[k] = ITEMS[v["tag"]]
    with open(f, "w") as h:
        json.dump(j, h, indent=2); h.write("\n")
# R12: the Tinkers dagger is the knife
os.makedirs("c/tags/item/tools", exist_ok=True)
with open("c/tags/item/tools/knife.json", "w") as h:
    json.dump({"replace": False, "values": ["tconstruct:dagger"]}, h, indent=2); h.write("\n")
