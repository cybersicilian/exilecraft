"""Gear wave 3 consolidation: run from datapacks/exile-progression/data. Reads the content index for originals."""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. A run on 30 Nov re-added 14 files recipe_rules.py folded.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/gear/wave3_datapack.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import glob, json, os
IDX = _IDX
R = {}
for f in glob.glob(os.path.join(IDX, "*.json")):
    d = json.load(open(f))
    def walk(d):
        R.update(d.get("recipes", {}))
        for s in d.get("jarjar", {}).values():
            walk(s)
    walk(d)
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
def w(rid, obj):
    ns, p = rid.split(":", 1)
    f = f"{ns}/recipe/{p}.json"
    os.makedirs(os.path.dirname(f), exist_ok=True)
    with open(f, "w") as h:
        json.dump(obj, h, indent=2); h.write("\n")
def swap(rid, old, new):
    s = json.dumps(R[rid]).replace(json.dumps(old), json.dumps(new))
    w(rid, json.loads(s))
off = """tconstruct:common/materials/steel_block_from_ingots tconstruct:common/materials/steel_ingot_from_block
tconstruct:common/materials/steel_ingot_from_nuggets tconstruct:common/materials/steel_nugget_from_ingot
tconstruct:common/materials/steel_nugget_smelting tconstruct:common/materials/steel_nugget_blasting
tconstruct:common/materials/copper_ingot_from_nuggets tconstruct:common/materials/copper_nugget_from_ingot
tconstruct:common/gold_bars
tconstruct:tables/crafting_station tconstruct:tables/crafting_station_from_logs tconstruct:tables/crafting_station_from_tables
parcool:hook parcool:traceur_boots""".split()
for r in off:
    w(r, OFF)
# casting results by survivor id
for rid, new in {"tconstruct:smeltery/casting/metal/steel/block": "alloyed:steel_block",
                 "tconstruct:smeltery/casting/metal/steel/ingot_gold_cast": "alloyed:steel_ingot",
                 "tconstruct:smeltery/casting/metal/steel/ingot_sand_cast": "alloyed:steel_ingot",
                 "tconstruct:smeltery/casting/metal/steel/nugget_gold_cast": "alloyed:steel_nugget",
                 "tconstruct:smeltery/casting/metal/steel/nugget_sand_cast": "alloyed:steel_nugget",
                 "tconstruct:smeltery/casting/metal/copper/nugget_gold_cast": "create:copper_nugget",
                 "tconstruct:smeltery/casting/metal/copper/nugget_sand_cast": "create:copper_nugget",
                 "tconstruct:smeltery/casting/metal/gold/bars": "quark:gold_bars"}.items():
    j = dict(R[rid]); j["result"] = new; w(rid, j)
swap("tconstruct:smeltery/melting/metal/gold/nugget_3", "tconstruct:gold_bars", "quark:gold_bars")
swap("tconstruct:smeltery/scorched/table", "tconstruct:gold_bars", "quark:gold_bars")
# honey: Create's fluid is the one honey
swap("tconstruct:gadgets/cake/blood", "tconstruct:honey_bucket", "create:honey_bucket")
for rid in ("tconstruct:smeltery/melting/slime/honey_block", "tconstruct:tools/materials/melting/honey"):
    j = json.loads(json.dumps(R[rid])); j["result"].pop("tag"); j["result"]["fluid"] = "create:honey"; w(rid, j)
# crafting station is cut: the crafting-table modifier takes a crafting table
swap("tconstruct:tools/modifiers/ability/crafting_table", "tconstruct:crafting_station", "minecraft:crafting_table")
# ParCool hook folded into the grappling hook (hook was 3 iron ingots)
w("parcool:grappling_hook", {"type": "minecraft:crafting_shaped", "pattern": [" II", " sI", "iIi"],
  "key": {"I": {"item": "minecraft:iron_ingot"}, "i": {"item": "minecraft:iron_nugget"}, "s": {"item": "minecraft:string"}},
  "result": {"count": 1, "id": "parcool:grappling_hook"}})
# name fluids by id in the recipes touched here (the hole checker reads fluid tags as item tags)
FL = {"c:molten_copper": "tconstruct:molten_copper", "c:molten_gold": "tconstruct:molten_gold", "c:molten_steel": "tconstruct:molten_steel"}
for f in (glob.glob("tconstruct/recipe/smeltery/casting/metal/steel/*.json") + glob.glob("tconstruct/recipe/smeltery/casting/metal/copper/nugget_*.json")
          + ["tconstruct/recipe/smeltery/casting/metal/gold/bars.json"]):
    j = json.load(open(f))
    if j.get("neoforge:conditions") == OFF["neoforge:conditions"]:
        continue
    for k in ("fluid", "result"):
        v = j.get(k)
        if isinstance(v, dict) and v.get("tag") in FL:
            v["fluid"] = FL[v.pop("tag")]
    with open(f, "w") as h:
        json.dump(j, h, indent=2); h.write("\n")
