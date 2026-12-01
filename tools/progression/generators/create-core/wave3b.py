#!/usr/bin/env python3
"""create-core wave 3b: the frameworks auditor's fluid and colour frameworks. Idempotent; run after wave3.py.

    python3 tools/progression/generators/create-core/wave3b.py
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/create-core.csv is kept by hand now. A run on 30 Nov changed 232 files.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/create-core.csv"), "generators/create-core/wave3b.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import csv, glob, json, os

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/create-core.csv")
IDX = _IDX + "/"
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
COLOURS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
           "purple", "blue", "brown", "green", "red", "black"]


def recipes(pat):
    return json.load(open(glob.glob(IDX + pat)[0]))["recipes"]


def put(rid, obj):
    ns, path = rid.split(":", 1)
    p = os.path.join(DP, ns, "recipe", path + ".json")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


# 2. Create: Connected's dyeing catalysts: every recipe that makes or uses one
for r, j in recipes("create_connected*").items():
    if "fan_dyeing_catalyst" in json.dumps(j) or "fan_dyeing_catalyst" in r:
        put(r, OFF)
# 3. Dragons Plus's non-vanilla dye fluids: their recipes
for r, j in recipes("CreateDragonsPlus*").items():
    s = r + json.dumps(j)
    if any(k in s for k in ("dye_depot_", "dyenamics_", "arts_and_crafts_bleached")):
        put(r, OFF)

# 4. Things and Misc slime fluid becomes Tinkers' earth slime
TAM = recipes("create_things_and_misc*")
put("create_things_and_misc:slimefluidcraft", {
    "type": "create:mixing",
    "ingredients": [{"tag": "c:slime_balls"}],
    "results": [{"amount": 250, "id": "tconstruct:earth_slime"}],
})
put("create_things_and_misc:slime_emptiying", OFF)  # its bucket merges into Tinkers' earth slime bucket
put("create_things_and_misc:porridgecraft", {
    "type": "create:filling",
    "ingredients": [{"item": "create:blaze_cake_base"}, {"type": "neoforge:tag", "tag": "c:slime", "amount": 250}],
    "results": [{"id": "create_things_and_misc:slime_cake"}],
})

# 6. Fan dyeing (Garnished's dye blowing through a dye fluid) and washing back to the plain form
SETS = {  # tag of the whole set, id pattern, washed form
    "valve_handle": ("create:valve_handles", "create:{c}_valve_handle", "create:copper_valve_handle"),
    "postbox": ("create:postboxes", "create:{c}_postbox", "create:white_postbox"),
    "table_cloth": ("create:dyed_table_cloths", "create:{c}_table_cloth", "create:white_table_cloth"),
    # gear asked: Tinkers' clear stained glass and panes (the recipes are Create's machines)
    "clear_stained_glass": (["tconstruct:clear_glass"] + [f"tconstruct:{c}_clear_stained_glass" for c in COLOURS],
                            "tconstruct:{c}_clear_stained_glass", "tconstruct:clear_glass"),
    "clear_stained_glass_pane": (["tconstruct:clear_glass_pane"] + [f"tconstruct:{c}_clear_stained_glass_pane" for c in COLOURS],
                                 "tconstruct:{c}_clear_stained_glass_pane", "tconstruct:clear_glass_pane"),
}
for name, (tag, pat, plain) in SETS.items():
    for c in COLOURS:
        put(f"create:dye_blowing/{c}/{name}", {
            "type": f"garnished:{c}_dye_blowing",
            "ingredients": [{"tag": tag} if isinstance(tag, str) else [{"item": i} for i in tag if i != pat.format(c=c)]],
            "results": [{"count": 1, "item": {"id": pat.format(c=c)}}],
        })
        if pat.format(c=c) != plain:
            put(f"create:splashing/{name}/{c}", {
                "type": "create:splashing",
                "ingredients": [{"item": pat.format(c=c)}],
                "results": [{"id": plain}],
            })

# ---- ledger
rows = list(csv.DictReader(open(LEDGER)))
FIELDS = list(rows[0].keys())
CUT = dict(act="-", gate="Not offered: see replaced_by", station="", skill="", level="", mechanism="datapack")


def add(mod, item, change, rep, notes, act="-", mech="datapack", kind=""):
    rows[:] = [r for r in rows if not (r["item"] == item and r["notes"].startswith("Wave 3b"))]
    r = {k: "" for k in FIELDS}
    r.update(CUT, mod=mod, item=item, change=change, replaced_by=rep, notes="Wave 3b: " + notes, mechanism=mech,
             act=act, kind=kind)
    rows.append(r)


def edit(item, **kw):
    for r in rows:
        if r["item"] == item:
            r.update(kw)


edit("mechanic:fan_coloring", **dict(CUT, mechanism="config"), change="cut", replaced_by="mechanic:garnished_dye_blowing",
     notes="Wave 3b: enableBulkColoring = false; Garnished's dye blowing takes the same Dragons Plus dye fluid")
edit("mechanic:fan_catalysts", notes="Each catalyst is reachable at the act of its source block (soul fire 4, sculk 6, "
     "the End 8). Dyeing catalysts are cut: a Dragons Plus dye fluid source in front of the fan does it")
add("create_connected", "create_connected:*_fan_dyeing_catalyst", "cut",
    "A Dragons Plus dye fluid source in front of the fan (Garnished's dye blowing)",
    "16 vanilla and 16 dye_depot catalysts; filling and emptying recipes removed")
for g in ("create_dragons_plus:dye_depot_*", "create_dragons_plus:dyenamics_*", "create_dragons_plus:arts_and_crafts_bleached_*"):
    add("create_dragons_plus", g, "hide", "create_dragons_plus:<colour>_dye (the 16 vanilla dye fluids)",
        "buckets and fluid blocks of non-vanilla colours; mixing recipes removed", act="1")
add("create_things_and_misc", "create_things_and_misc:slime_bucket", "merge", "tconstruct:earth_slime_bucket",
    "the mixer now makes Tinkers' earth slime from #c:slime_balls; the slime cake takes #c:slime", act="0")
add("create_things_and_misc", "create_things_and_misc:slime", "merge", "#c:slime (tconstruct:earth_slime fluid)",
    "same fluid (#c:slime)", act="0", kind="fluid")
for i, v in (("create_dragons_plus:fragile_fluid_tank", "Engineering 10; gold"),
             ("create_dragons_plus:levitite_fragile_fluid_tank", "Engineering 10; levitite (Aeronautics)")):
    edit(i, notes="Wave 3b: kept. A ship tank for Simulated/Aeronautics (needs the simulated mod, tagged "
                  "sable:fragile): it shatters on impact; the levitite one floats. Not a carried canister")
add("create", "mechanic:create_dye_blowing_sets", "keep", "",
    "Garnished dye blowing for valve handles, postboxes, dyed table cloths and Tinkers' clear stained glass and panes (16 colours); washing returns the plain "
    "form. Toolboxes keep create:toolbox_dyeing (contents kept)", act="1", kind="mechanic")
add("create", "mechanic:sail_nixie_world_dyeing", "hook", "",
    "Create's sails and nixie tubes are dyed by using a dye on the placed block (no dyed items exist, so no fan recipe "
    "can be written). Needs a Core hook to block in-world painting, or a ruling that keeps it", act="0",
    mech="core-hook", kind="mechanic")
for r in rows:
    if r["item"] == "mechanic:create_dye_blowing_sets":
        r.update(gate="Fan through a dye fluid source (Garnished dye blowing)", station="create:encased_fan")
    if r["item"] == "mechanic:sail_nixie_world_dyeing":
        r.update(gate="Dye used on the placed block")

with open(LEDGER, "w", newline="") as f:
    w = csv.DictWriter(f, fieldnames=FIELDS)
    w.writeheader()
    w.writerows(rows)
print("rows", len(rows))
