# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data/twilightforest is kept by hand now. A run on 30 Nov changed 124 files.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data/twilightforest"), "generators/twilight/gen_recipes.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import json, os, re
IDX = json.load(open(_IDX + "/twilightforest-1.21.1-4.8.3345-universal.json"))
R = IDX["recipes"]
DP = _REPO + "/datapacks/exile-progression/data/twilightforest/recipe"
FALSE = {"neoforge:conditions": [{"type": "neoforge:false"}]}
# wave 3: TF mangrove merges into vanilla mangrove; TF chests into the vanilla chests; maze slime into slime; tannin folded; arctic fur cut
WAVE3_CUT = {"mangrove_boat", "mangrove_chest_boat", "compressed_blocks/maze_slime", "compressed_blocks/reversed/maze_slime_block",
             "lead_maze_ver", "magma_cream_maze_ver", "sticky_piston_maze_ver", "gelatinous_maze_slime_drop", "tannin",
             "compressed_blocks/arctic_fur_block", "compressed_blocks/reversed/arctic_fur_block"}
cut = []
for rid in sorted(R):
    p = rid.split(":", 1)[1]
    if not rid.startswith("twilightforest:"):
        continue
    if (p.startswith("equipment/") and "travellers_" not in p) or p in ("uncrafting_table", "copper_ingot_to_nuggets", "copper_nuggets_to_ingot", "rope", "carminite_reactor") \
       or p.startswith("charm_of_") or re.match(r"material/(smelted|blasted)_(copper|gold|iron)_nugget$", p) or re.search(r"/auto_repair_modifier", p) \
       or p in ("relinquish_keepsakes", "add_modifier_to_travellers_gear/travellers_vest/arrow_magnetism_modifier") \
       or p in WAVE3_CUT or re.match(r"wood/(\w+_)?(trapped_)?chest$", p) or re.match(r"wood/mangrove_", p):
        cut.append(p)
for p in cut:
    f = os.path.join(DP, p + ".json"); os.makedirs(os.path.dirname(f), exist_ok=True)
    json.dump(FALSE, open(f, "w"), indent=2)
# rewrites
def write(p, obj):
    f = os.path.join(DP, p + ".json"); os.makedirs(os.path.dirname(f), exist_ok=True); json.dump(obj, open(f, "w"), indent=2)
r = json.loads(json.dumps(R["twilightforest:material/raw_ironwood"]))
r["ingredients"] = [{"item": "twilightforest:liveroot"}, {"tag": "c:raw_materials/iron"}, {"tag": "c:nuggets/gold"}]
write("material/raw_ironwood", r)
r = json.loads(json.dumps(R["twilightforest:mason_jar"]))
r["key"]["G"] = {"tag": "c:glass_blocks/colorless"}
write("mason_jar", r)
write("exile/wrought_iron_bar", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [{"tag": "c:ingots/iron"}, {"tag": "c:ingots/iron"}, {"tag": "c:nuggets/cobalt"}], "result": {"id": "twilightforest:wrought_iron_bar", "count": 2}})
# hollow logs (boot test): Every Compat templates on these, so retarget them to the survivor instead of disabling them
HOLLOW = {"acacia_log": "quark:hollow_acacia_log", "birch_log": "quark:hollow_birch_log", "cherry_log": "quark:hollow_cherry_log",
          "crimson_stem": "quark:hollow_crimson_stem", "dark_oak_log": "quark:hollow_dark_oak_log", "jungle_log": "quark:hollow_jungle_log",
          "vangrove_log": "quark:hollow_mangrove_log", "oak_log": "quark:hollow_oak_log", "spruce_log": "quark:hollow_spruce_log",
          "warped_stem": "quark:hollow_warped_stem", "mangrove_log": "quark:hollow_mangrove_log"}
retarget = []
for rid in sorted(R):
    m = re.match(r"twilightforest:(stonecutting/\w+/hollow_(\w+))$", rid)
    if m and m.group(2) in HOLLOW:
        r = json.loads(json.dumps(R[rid])); r["result"]["id"] = HOLLOW[m.group(2)]
        write(m.group(1), r); retarget.append(m.group(1))
print(len(retarget), "hollow-log recipes retargeted:", retarget)
r = json.loads(json.dumps(R["twilightforest:treated_leather"]))
r["ingredients"] = [i for i in R["twilightforest:tannin"]["ingredients"]] + [{"tag": "c:leathers"}]
write("treated_leather", r)
r = json.loads(json.dumps(R["twilightforest:add_modifier_to_travellers_gear/travellers_boots/water_walk_modifier"]))
r["pattern"]["key"]["S"] = {"tag": "c:slime_balls"}
write("add_modifier_to_travellers_gear/travellers_boots/water_walk_modifier", r)
print(len(cut), "removed:", cut)
