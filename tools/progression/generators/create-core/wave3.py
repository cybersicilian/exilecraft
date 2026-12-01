#!/usr/bin/env python3
"""create-core wave 3: consolidation (one way per job per act). Idempotent; run after wave2.py.

    python3 tools/progression/generators/create-core/wave3.py
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/create-core.csv is kept by hand now. A run on 30 Nov rewrote create-core.csv (163+/163-) and re-added 400+ files recipe_rules.py folded.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/create-core.csv"), "generators/create-core/wave3.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import csv, glob, json, os

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/create-core.csv")
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile")
IDX = _IDX + "/"
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}


def jar(pat):
    return json.load(open(glob.glob(IDX + pat)[0]))


def recipes(pat):
    out = {}
    def walk(d):
        out.update(d.get("recipes", {}))
        for j in d.get("jarjar", {}).values():
            walk(j)
    walk(jar(pat))
    return out


def put(rid, obj):
    ns, path = rid.split(":", 1)
    p = os.path.join(DP, ns, "recipe", path + ".json")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def swap(obj, old, new):
    return json.loads(json.dumps(obj).replace(f'"{old}"', f'"{new}"'))


MIXED = recipes("create_mixed_casing*")
WRENCH = recipes("create-extended-wrenches*")
PETROL = recipes("petrolsparts*")

DISABLE = (
    # Create: Mixed Casing: every recipe (Create Encased does each casing part, for every wood)
    [r for r in MIXED if r.startswith("create_mixed_casing:")]
    # Extended Wrenches: a second, cosmetic wrench (Create's wrench is the one)
    + [r for r in WRENCH if r.startswith("extendedwrenches:")]
    + [
        # Petrol's shaftless cogwheels (Gears n' Kinetics' are the shaftless set)
        "petrolsparts:cutting/shaftless_cogwheel", "petrolsparts:cutting/shaftless_cogwheel_from_cogwheel",
        "petrolsparts:cutting/large_shaftless_cogwheel", "petrolsparts:cutting/large_shaftless_cogwheel_from_large_cogwheel",
        "petrolsparts:crafting/cogwheel_from_shaftless_cogwheel",
        "petrolsparts:crafting/large_cogwheel_from_large_shaftless_cogwheel",
        # Petrol's brass depot (Create Encased has a depot per casing)
        "petrolsparts:crafting/brass_depot",
        # Gears n' Kinetics' andesite cogwheels (Create Encased's andesite cogwheel)
        "gnkinetics:crafting/andesite_cogwheel", "gnkinetics:crafting/andesite_cogwheel_from_conversion",
        "gnkinetics:crafting/shaftless_andesite_cogwheel_from_conversion",
        # Create: Connected's brass gearbox (Create Encased's)
        "create_connected:crafting/kinetics/brass_gearbox", "create_connected:crafting/kinetics/brass_gearbox_from_conversion",
        "create_connected:crafting/kinetics/vertical_brass_gearbox_from_conversion",
        # Things and Misc: second routes and an empty step
        "create_things_and_misc:train_stop_craft",          # Steam 'n' Rails' buffers
        "create_things_and_misc:crushed_magma_crush", "create_things_and_misc:magma_cream_craft",  # vanilla magma cream
        "create_things_and_misc:gluepackagingcraft", "create_things_and_misc:glue_fluid_craft",    # Create's super glue
        "create_things_and_misc:sprinklerheadcraft",        # folded into the sprinkler
        # storage: ender dust merged into Garnished's crushed ender pearl
        "create:milling/compat/ae2/ender_pearl",
    ]
)
for r in DISABLE:
    put(r, OFF)

# retarget recipes that used a loser
for rid, (old, new) in {
    "petrolsparts:crafting/differential": ("petrolsparts:shaftless_cogwheel", "gnkinetics:shaftless_cogwheel"),
    "petrolsparts:cutting/coaxial_cogwheel_from_shaftless_cogwheel": ("petrolsparts:shaftless_cogwheel", "gnkinetics:shaftless_cogwheel"),
    "petrolsparts:cutting/large_coaxial_cogwheel_from_large_shaftless_cogwheel": ("petrolsparts:large_shaftless_cogwheel", "gnkinetics:shaftless_large_cogwheel"),
}.items():
    put(rid, swap(PETROL[rid], old, new))

# fold: the sprinkler takes copper ingots where it took three crafted heads (copper ingot + dried kelp)
put("create_things_and_misc:sprinkler_craft", {
    "type": "minecraft:crafting_shaped",
    "key": {"1": {"tag": "c:ingots/copper"}, "4": {"item": "create:propeller"},
            "6": {"item": "create:copper_casing"}, "7": {"item": "create:fluid_tank"}},
    "pattern": [" 1 ", "141", "676"],
    "result": {"id": "create_things_and_misc:sprinkler", "count": 1},
})

# Core data: Mixed Casing no longer pays Building XP
p = os.path.join(CORE, "machine_xp/create_mixed_casing.json")
if os.path.exists(p):
    os.remove(p)

# ---- ledger
rows = list(csv.DictReader(open(LEDGER)))
FIELDS = list(rows[0].keys())
CUT = dict(act="-", gate="Not offered: see replaced_by", station="", skill="", level="", mechanism="datapack")


def edit(pred, **kw):
    for r in rows:
        if pred(r["item"]):
            r.update(kw)


def add(mod, item, change, rep, notes, mech="datapack"):
    rows[:] = [r for r in rows if not (r["item"] == item and r["notes"].startswith("Wave 3"))]
    r = {k: "" for k in FIELDS}
    r.update(CUT, mod=mod, item=item, change=change, replaced_by=rep, notes=notes, mechanism=mech)
    if change == "merge":  # a merge row keeps the act where the loser stood
        prior = [x["act"] for x in rows if x["item"] == item and x["act"].isdigit()]
        r["act"] = prior[0] if prior else ("5" if "railway" in item else "1")
    rows.append(r)


edit(lambda i: i.startswith("create_mixed_casing:"), **CUT, change="cut",
     replaced_by="createcasing:* (the same casing part; Create Encased covers every wood)",
     notes="Wave 3: Mixed Casing duplicates Create Encased (four woods only); every recipe removed")
MC_CREATE = ["copper_encased_shaft", "copper_encased_cogwheel", "copper_encased_large_cogwheel",
             "andesite_encased_fluid_pipe", "brass_encased_fluid_pipe", "railway_encased_shaft",
             "railway_encased_cogwheel", "railway_encased_large_cogwheel", "railway_encased_fluid_pipe"]
for n in MC_CREATE:
    add("create", "create:" + n, "merge", "createcasing:" + n,
        "Wave 3: registered in create: by Mixed Casing; Create Encased's block does the same job")
for n in ("brass_gearbox", "vertical_brass_gearbox", "copper_gearbox", "vertical_copper_gearbox",
          "railway_gearbox", "vertical_railway_gearbox"):
    add("create_mixed_casing", "create_mixed_casing:" + n, "merge", "createcasing:" + n, "Wave 3: same gearbox")
for n in ("brass_gearbox", "vertical_brass_gearbox"):
    add("create_connected", "create_connected:" + n, "merge", "createcasing:" + n,
        "Wave 3: same gearbox; features.brass_gearbox = false", "config")
add("gnkinetics", "gnkinetics:andesite_cogwheel", "merge", "createcasing:andesite_cogwheel", "Wave 3: same cogwheel look")
add("gnkinetics", "gnkinetics:shaftless_andesite_cogwheel", "merge", "gnkinetics:shaftless_cogwheel",
    "Wave 3: its only recipe converted the merged andesite cogwheel")
add("petrolsparts", "petrolsparts:shaftless_cogwheel", "merge", "gnkinetics:shaftless_cogwheel",
    "Wave 3: same part; the differential and coaxial cogwheel recipes now take Gears n' Kinetics'")
add("petrolsparts", "petrolsparts:large_shaftless_cogwheel", "merge", "gnkinetics:shaftless_large_cogwheel", "Wave 3: same part")
add("petrolsparts", "petrolsparts:brass_depot", "merge", "createcasing:brass_depot", "Wave 3: Create Encased has a depot per casing")
add("createcasing", "createcasing:zinc_sheet", "merge", "chemlib:zinc_plate",
    "Wave 3: #c:plates/zinc, Almost Unified's priority picks ChemLib", "config")
add("createcasing", "createcasing:andesite_sheet", "merge", "createdeco:andesite_sheet",
    "Wave 3: #c:plates/andesite_alloy, Almost Unified's priority picks Create Deco", "config")
edit(lambda i: i.startswith("extendedwrenches:") and "nope_fake" not in i, **CUT, change="cut",
     replaced_by="create:wrench", notes="Wave 3: a second wrench (cosmetic parts and augments); Create's wrench is the one")
edit(lambda i: i == "create_things_and_misc:train_stop", **dict(CUT, act="4"), change="merge", replaced_by="railways:buffer",
     notes="Wave 3: Steam 'n' Rails' buffers (every style) do the job")
edit(lambda i: i == "create_things_and_misc:crushed_magma", **CUT, change="cut", replaced_by="minecraft:magma_cream",
     notes="Wave 3: a second magma cream route; the vanilla recipe stands")
edit(lambda i: i == "create_things_and_misc:glue_packaging", **CUT, change="cut", replaced_by="create:super_glue",
     notes="Wave 3: a second super glue route (fill a package with slime); Create's recipe stands")
edit(lambda i: i == "create_things_and_misc:sprinkler_head", **CUT, change="cut",
     replaced_by="create_things_and_misc:sprinkler", notes="Wave 3: folded; the sprinkler takes copper ingots")

with open(LEDGER, "w", newline="") as f:
    w = csv.DictWriter(f, fieldnames=FIELDS, extrasaction="ignore")
    w.writeheader()
    w.writerows(rows)
print("recipes", len(DISABLE) + 4, "rows", len(rows))
