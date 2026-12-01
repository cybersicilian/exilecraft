# RETIRED (2026-11-30, #1293): docs/progression/ledger/create-power.csv is kept by hand now. A run on 30 Nov changed 224 files (465+/603- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/create-power.csv"), "generators/create-power/gen.py")
# create-power generator: writes docs/progression/ledger/create-power.csv and the data pack files for the
# eight create-power mods. Run from the repo root: python3 tools/progression/generators/create-power/gen.py
# rows.py holds the ledger rows, rewrites.py the recipe rewrites/additions (REWRITES, EXTRA).
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO, index_json as _index_json  # noqa: E402  (#1042)
import csv, json, os, re, fnmatch, copy, sys
sys.path.insert(0, os.path.dirname(__file__))
exec(open(os.path.join(os.path.dirname(__file__), "rows.py")).read())

REPO = _REPO
IDX = _IDX
DP = f"{REPO}/datapacks/exile-progression/data"
JARS = {
    "createaddition": "createaddition-1.7.2",
    "create_new_age": "create-new-age-1.2.0+neoforge-mc1.21.1",
    "createbiomass": "createbiomass-1.0.1-1.21.1-neoforge",
    "createdieselgenerators": "createdieselgenerators-1.21.1-1.3.16",
    AE: "create_advanced_electricity-neoforge-1.21.1_1.0.10",
    "create_better_motors": "create_better_motors-4.0.0",
    "powergrid": "powergrid-mc1.21.1-0.6.2",
    "create_stats": "create_stats-1.16.0",
}
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]

# ---- 1. ledger
with open(f"{REPO}/docs/progression/ledger/create-power.csv", "w", newline="", encoding="utf-8") as f:
    w = csv.writer(f)
    w.writerow(COLS)
    for row in R:
        w.writerow(row)

# ---- 2. ids and per-id rows
data, ids = {}, {}
for ns, j in JARS.items():
    d = _index_json(j, IDX)
    data[ns] = d
    s = set(d.get("items", [])) | set(d.get("blocks", []))
    for k in d.get("lang", {}):
        p = k.split(".")
        if p[0] in ("item", "block") and len(p) == 3 and p[1] == ns:
            s.add(f"{ns}:{p[2]}")
    ids[ns] = s
per_id = {}
for row in R:
    it = row[1]
    if it.startswith(("recipe:", "mechanic:")):
        continue
    ns = it.split(":")[0]
    for i in sorted(ids.get(ns, ())):
        if fnmatch.fnmatchcase(i, it):
            per_id[i] = row
HIDDEN = {i for i, row in per_id.items() if row[9] in ("cut", "hide", "merge")}
uncovered = {ns: sorted(s - set(per_id)) for ns, s in ids.items()}
for ns, u in uncovered.items():
    if u:
        print("UNCOVERED", ns, u)

recipe_rows = [row for row in R if row[1].startswith("recipe:")]
def recipe_row(rid):
    hit = None
    for row in recipe_rows:
        if fnmatch.fnmatchcase(rid, row[1][7:]):
            hit = row
    return hit

def outputs(r):
    out = []
    def grab(o):
        if isinstance(o, dict):
            if "id" in o and isinstance(o["id"], str):
                out.append(o["id"])
            for v in o.values():
                grab(v)
        elif isinstance(o, list):
            for v in o:
                grab(v)
    grab(r.get("result"))
    grab(r.get("results"))
    return out

def inputs(r):
    s = json.dumps({k: v for k, v in r.items() if k not in ("result", "results")})
    return set(re.findall(r'"(?:item|id)": "([^"]+)"', s))

REMOVE = {"neoforge:conditions": [{"type": "neoforge:false"}]}
def wjson(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")

def rpath(rid):
    ns, p = rid.split(":", 1)
    return f"{DP}/{ns}/recipe/{p}.json"

# ---- 3. explicit rewrites (filled by rewrites.py)
REWRITES = {}
exec(open(os.path.join(os.path.dirname(__file__), "rewrites.py")).read())

# ---- AE: item -> tag conversion for every kept recipe
TAGMAP = {
    "minecraft:iron_ingot": "c:ingots/iron", "minecraft:copper_ingot": "c:ingots/copper", "minecraft:gold_ingot": "c:ingots/gold",
    "create:brass_ingot": "c:ingots/brass", "create:zinc_ingot": "c:ingots/zinc", "createaddition:electrum_ingot": "c:ingots/electrum",
    "minecraft:iron_nugget": "c:nuggets/iron", "minecraft:gold_nugget": "c:nuggets/gold", "create:copper_nugget": "c:nuggets/copper",
    "create:brass_nugget": "c:nuggets/brass", "createaddition:electrum_nugget": "c:nuggets/electrum",
    "create:iron_sheet": "c:plates/iron", "create:copper_sheet": "c:plates/copper", "create:golden_sheet": "c:plates/gold", "create:brass_sheet": "c:plates/brass",
    "createaddition:copper_wire": "c:wires/copper", "createaddition:gold_wire": "c:wires/gold", "createaddition:electrum_wire": "c:wires/electrum", "createaddition:iron_wire": "c:wires/iron",
    "minecraft:iron_block": "c:storage_blocks/iron", "minecraft:copper_block": "c:storage_blocks/copper", "minecraft:redstone_block": "c:storage_blocks/redstone",
    "minecraft:redstone": "c:dusts/redstone", "minecraft:glowstone_dust": "c:dusts/glowstone", "minecraft:quartz": "c:gems/quartz", "minecraft:lapis_lazuli": "c:gems/lapis",
    "minecraft:glass": "c:glass_blocks/colorless", "minecraft:glass_pane": "c:glass_panes/colorless", "minecraft:leather": "c:leathers", "minecraft:stick": "c:rods/wooden",
    "minecraft:obsidian": "c:obsidians", "minecraft:string": "c:strings", "minecraft:white_wool": "c:dyed/white",
    "minecraft:smooth_stone": "c:stones", "minecraft:stone": "c:stones", "minecraft:clay_ball": "c:clay",
}
for c in ["white", "red", "yellow", "green", "black", "orange", "blue"]:
    TAGMAP[f"minecraft:{c}_dye"] = f"c:dyes/{c}"
TAGMAP.pop("minecraft:white_wool")
FLINT = True
TAGMAP.pop("minecraft:smooth_stone"); TAGMAP.pop("minecraft:stone"); TAGMAP.pop("minecraft:clay_ball")

def tagify(o):
    if isinstance(o, dict):
        if set(o) == {"item"} and o["item"] == "minecraft:flint_and_steel":
            return {"item": "minecraft:flint"}
        if set(o) == {"item"} and o["item"] in TAGMAP:
            return {"tag": TAGMAP[o["item"]]}
        return {k: tagify(v) for k, v in o.items()}
    if isinstance(o, list):
        return [tagify(v) for v in o]
    return o

STEEL = {"steel_door", "steel_hatch", "pylon_arm", "pylon_foot", "pylon_segment", "pylon_top", "transformer_box", "mast_lightning_rod"}
for rid, rec in EXTRA.items():
    wjson(rpath(rid), rec)
stats = {"removed": 0, "rewritten": 0}
for ns, d in data.items():
    for rid, rec in d.get("recipes", {}).items():
        if not rid.startswith(ns + ":"):
            continue
        row = recipe_row(rid)
        outs = outputs(rec)
        cut_out = any(o in HIDDEN for o in outs)
        cut_in = any(i in HIDDEN for i in inputs(rec)) and rid not in REWRITES
        if rid in REWRITES:
            new = REWRITES[rid]
            if new is None:
                wjson(rpath(rid), REMOVE); stats["removed"] += 1
            else:
                wjson(rpath(rid), new); stats["rewritten"] += 1
            continue
        if (row and row[9] == "cut") or (cut_out and not (row and row[9] != "cut")):
            wjson(rpath(rid), REMOVE); stats["removed"] += 1
            continue
        if cut_in or ns in ("create_stats", "powergrid", "create_better_motors"):
            wjson(rpath(rid), REMOVE); stats["removed"] += 1
            continue
        if ns == AE:
            new = tagify(rec)
            if rid.split(":")[1] in STEEL:
                new = json.loads(json.dumps(new).replace('"c:plates/iron"', '"c:plates/steel"'))
            if new != rec:
                wjson(rpath(rid), new); stats["rewritten"] += 1
print(stats)

# ---- 4. worldgen and tags
for p in ["create_new_age/neoforge/biome_modifier/magnetite_block", "create_new_age/neoforge/biome_modifier/thorium_ore",
          "create_better_motors/neoforge/biome_modifier/deepslate_reggarfonite_ore_biome_modifier",
          "create_stats/neoforge/biome_modifier/blueberry_bush_patch", "create_stats/neoforge/biome_modifier/cinnamon_shrub_patch",
          "create_stats/neoforge/biome_modifier/strawberry_patch", "create_stats/neoforge/biome_modifier/vanilla_bean_patch"]:
    wjson(f"{DP}/{p}.json", {"type": "neoforge:none"})
wjson(f"{DP}/createbiomass/tags/item/biomass_sources.json", {"replace": False, "values": [
    {"id": "#minecraft:leaves", "required": False}, {"id": "#minecraft:flowers", "required": False},
    {"id": "minecraft:short_grass", "required": False}, {"id": "minecraft:tall_grass", "required": False},
    {"id": "minecraft:fern", "required": False}, {"id": "minecraft:large_fern", "required": False},
    {"id": "minecraft:vine", "required": False}, {"id": "minecraft:kelp", "required": False},
    {"id": "minecraft:seagrass", "required": False}, {"id": "minecraft:lily_pad", "required": False}]})
print("rows", len(R), "ids", sum(len(s) for s in ids.values()), "hidden", len(HIDDEN))
json.dump(sorted(HIDDEN), open(os.path.join(os.path.dirname(__file__), "hidden.json"), "w"))
