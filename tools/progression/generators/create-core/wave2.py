#!/usr/bin/env python3
"""create-core wave 2: cross-family requests, holes and rulings R2, R6, R7. Idempotent.

    python3 tools/progression/generators/create-core/wave2.py

Run after the first-pass generators (gen_dp.py, gen_core.py, gen_ledger2.py in this folder, which were run from a
scratch folder holding the content-index helpers). Writes data pack recipe files and edits the create-core ledger.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/create-core.csv is kept by hand now. A run on 30 Nov changed 24 files (155+/155- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/create-core.csv"), "generators/create-core/wave2.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import csv, json, os

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/create-core.csv")
IDX = _IDX + "/create-1.21.1-6.0.10.json"
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}


def put(rid, obj):
    ns, path = rid.split(":", 1)
    p = os.path.join(DP, ns, "recipe", path + ".json")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


DISABLE = [
    # materials: Create Metallurgy recipes shipped in Create's namespace (their items are cut)
    "create:crushing/wolframite_ore",
    *[f"create:milling/crushed_raw_{m}" for m in ("copper", "gold", "iron", "tungsten", "zinc")],
    "create:pressing/graphite",
    *[f"create:splashing/dirty_{m}_dust" for m in ("copper", "gold", "iron", "tungsten", "zinc")],
    # emerald ore crushing stays (2026-11-29: emerald is a gem, never money)
    # create-power: Crafts & Additions' straw (cut, merged into Farmer's Delight straw)
    "create:rolling/bamboo", "create:rolling/paper",
    # vanilla family: LTAB's Luck IV mixing (create namespace)
    "create:potion_of_luck1",
    # R6: copycat panel and step hidden (FramedBlocks' panel and slab edge)
    "create:copycat_panel_from_ingots_zinc_stonecutting", "create:copycat_step_from_ingots_zinc_stonecutting",
    # nature/TF: one drying rack (Twilight Forest's)
    "petrolpark:shared/crafting/drying_rack", "petrolpark:shared/drying/wet_sponge",
    # vehicles: the blaze balloon and its cannon (flight is Aeronautics')
    "create_things_and_misc:blaze_burner_craft", "create_things_and_misc:canon_craft",
]
for r in DISABLE:
    put(r, OFF)

# create-power / materials: tuff and ochrum crushing back to Create's own JSON (other jars add electrum and
# reggarfonite). Create's own versions carry no experience nuggets.
create = json.load(open(IDX))["recipes"]
for r in ("create:crushing/tuff", "create:crushing/tuff_recycling",
          "create:crushing/ochrum", "create:crushing/ochrum_recycling"):
    put(r, create[r])

# gear cut shears: the ticket punch takes any #c:tools/shear (the Tinkers kama); a deployer damages, not uses, tools
put("create_things_and_misc:ticket_craft", {
    "type": "create:deploying",
    "ingredients": [{"item": "minecraft:paper"}, {"tag": "c:tools/shear"}],
    "keep_held_item": True,
    "results": [{"id": "create_things_and_misc:empty_ticket"}],
})

# R2: trains at Act 5. Train casing takes a cobalt ingot (Act 5) in place of the obsidian sheet; every station,
# signal, observer, controls and bogey is made from it. Track takes one cobalt nugget per piece.
put("create:item_application/railway_casing", {
    "type": "create:item_application",
    "ingredients": [{"item": "create:brass_casing"}, {"tag": "c:ingots/cobalt"}],
    "results": [{"id": "create:railway_casing"}],
})
track = json.loads(json.dumps(create["create:sequenced_assembly/track"]))
track["sequence"][0]["ingredients"][1] = {"tag": "c:nuggets/cobalt"}
put("create:sequenced_assembly/track", track)

# ---- ledger
rows = list(csv.DictReader(open(LEDGER)))
FIELDS = list(rows[0].keys())
T5 = "Engineering 30; train casing (brass casing and a cobalt ingot, Act 5)"


def edit(item, **kw):
    hit = False
    for r in rows:
        if r["item"] == item:
            r.update(kw)
            hit = True
    return hit


def add(**kw):
    r = {k: "" for k in FIELDS}
    r.update(kw)
    if not edit(r["item"], **{k: v for k, v in r.items() if k not in ("mod", "item")}):
        rows.append(r)


L5 = dict(act="5", skill="engineering", level="30", station="exile:engineering_bench")
edit("create:railway_casing", gate="Engineering 30; brass casing with a cobalt ingot (Act 5)", **L5,
     change="gate", mechanism="datapack", notes="R2: trains are Act 5 (was the obsidian sheet, Act 4)")
edit("create:track", gate="Engineering 30; sleepers with a cobalt nugget and an iron or zinc nugget (Act 5)", **L5,
     change="gate", mechanism="datapack", notes="R2: trains are Act 5")
edit("create:incomplete_track", gate="Engineering 30; Sequenced assembly", **L5)
for i in ("create:track_station", "create:track_signal", "create:track_observer", "create:controls",
          "create:small_bogey", "create:large_bogey"):
    edit(i, gate=T5, **L5)
for i in ("create:railway_encased_shaft", "create:railway_encased_cogwheel", "create:railway_encased_large_cogwheel",
          "create:railway_encased_fluid_pipe", "createcasing:*railway*"):
    edit(i, gate="Engineering 30; train casing (Act 5)", **L5)
for i in ("create:train_door", "create:train_trapdoor", "create_mixed_casing:*railway*"):
    edit(i, act="5", level="30", gate="Construction 30; train casing (Act 5)")
edit("create:sturdy_sheet", notes="Is #c:plates/obsidian; schedules and Things and Misc's parts (trains moved to cobalt)")
edit("mechanic:trains", act="5", gate="Train casing (cobalt), stations, schedules",
     notes="R2: Act 5 train rung; Steam 'n' Rails (vehicles) at 5 too")

# R6
for i, rep in (("create:copycat_panel", "framedblocks:framed_panel"), ("create:copycat_step", "framedblocks:framed_slab_edge")):
    edit(i, act="1", gate="Not offered: see replaced_by", station="", skill="", level="", change="hide",
         mechanism="datapack", replaced_by=rep,
         notes="R6: FramedBlocks covers it; zinc stonecutting removed. Kept registered for placed blocks and recipes that name it")
edit("create_connected:*copycat*", replaced_by="Copycats+ working copycats (copycats:copycat_cogwheel...) and FramedBlocks shapes")

# R7
for i in ("create:experience_nugget", "create:experience_block"):
    edit(i, replaced_by="create_enchantment_industry:experience",
         notes="R7: Liquid Resonance (CEI's experience fluid) replaces it; no vanilla XP (rule 8)")
edit("create_things_and_misc:experience_sheet", act="-", gate="Not offered: see replaced_by", station="", skill="",
     level="", change="cut", mechanism="datapack", replaced_by="create_enchantment_industry:experience",
     notes="Recipe removed in the first pass (made from experience nuggets)")

# vehicles' question
for i in ("create_things_and_misc:blaze_ballon*", "create_things_and_misc:blaze_balloon_fire"):
    edit(i, act="-", gate="Not offered: see replaced_by", station="", skill="", level="", change="cut",
         mechanism="datapack", replaced_by="aeronautics:adjustable_burner",
         notes="A sail on a blaze burner that floats a Balloon Blaze entity, plus a cannon that fires them; no tie to Aeronautics envelopes. Flight is vehicles'")

add(mod="petrolpark", item="petrolpark:shared/drying_rack", kind="block", act="-", gate="Not offered: see replaced_by",
    change="cut", mechanism="datapack", replaced_by="twilightforest:oak_drying_rack",
    notes="One drying rack (Twilight Forest's); recipe and Petrolpark's drying recipe removed")
add(mod="create_dragons_plus", item="mechanic:fan_coloring_contact", name="Dye fluid colours what touches it",
    kind="mechanic", act="-", gate="Not offered: see replaced_by", change="cut", mechanism="config",
    replaced_by="mechanic:fan_coloring", notes="[dyeFluid] contact and open-pipe colouring off; Garnished's dye blowing and fan colouring stay")
edit("mechanic:fan_ending", notes="Gated to Act 8 by its input: dragon's breath only comes from the End (dripstone duplication off). Covers cobblestone to end stone")

with open(LEDGER, "w", newline="") as f:
    w = csv.DictWriter(f, fieldnames=FIELDS)
    w.writeheader()
    w.writerows(rows)
print("recipes", len(DISABLE) + 7, "rows", len(rows))
