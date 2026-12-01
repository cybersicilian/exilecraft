"""Gear wave 3 ledger patch (consolidation): run after wave2_ledger.py. Idempotent."""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/gear.csv is kept by hand now. A run on 30 Nov rewrote gear.csv (117+/117- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/gear.csv"), "generators/gear/wave3_ledger.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import REPO as _REPO  # noqa: E402  (#1042)
import csv, os, sys
ROOT = sys.argv[1] if len(sys.argv) > 1 else _REPO
P = os.path.join(ROOT, "docs/progression/ledger/gear.csv")
rows = list(csv.DictReader(open(P)))
F = list(rows[0].keys())
def row(mod, item, name, kind, act, gate, station="", skill="", level="", change="keep", mech="", rep="", notes=""):
    return dict(zip(F, [mod, item, name, kind, str(act), gate, station, skill, str(level), change, mech, rep, notes]))
def merge(mod, item, name, kind, act, why, rep, mech="datapack"):
    return row(mod, item, name, kind, act, why, change="merge", mech=mech, rep=rep, notes="wave 3 consolidation")
REPL = {
 "tconstruct:steel_*": [
   merge("tconstruct", "tconstruct:steel_ingot", "Steel Ingot (Tinkers)", "item", 4, "One steel: Alloyed's (materials); Tinkers casts it", "alloyed:steel_ingot"),
   merge("tconstruct", "tconstruct:steel_nugget", "Steel Nugget (Tinkers)", "item", 4, "One steel nugget", "alloyed:steel_nugget"),
   merge("tconstruct", "tconstruct:steel_block", "Block of Steel (Tinkers)", "block", 4, "One steel block", "alloyed:steel_block"),
   row("tconstruct", "tconstruct:steel_cluster", "Steel Cluster", "block", 8, "Ender geode; melts to molten steel", notes="wave 3: kept, a melt source, not a storage form")],
 "tconstruct:copper_nugget": [merge("tconstruct", "tconstruct:copper_nugget", "Copper Nugget (Tinkers)", "item", 0, "One copper nugget: Create's (more recipes)", "create:copper_nugget")],
 "tconstruct:gold_bars": [merge("tconstruct", "tconstruct:gold_bars", "Gold Bars (Tinkers)", "block", 2, "One gold bars: Quark's (quark family's call); scorched table and casting retargeted", "quark:gold_bars")],
 "tconstruct:honey_[bf]*": [
   merge("tconstruct", "tconstruct:honey_fluid", "Honey (Tinkers fluid)", "fluid", 0, "One honey fluid: Create's; Tinkers melts honey into create:honey", "create:honey"),
   merge("tconstruct", "tconstruct:honey_bucket", "Honey Bucket (Tinkers)", "item", 0, "One honey bucket", "create:honey_bucket")],
 "tconstruct:mud_bricks": [
   merge("tconstruct", "tconstruct:mud_bricks", "Mud Bricks (Tinkers)", "block", 0, "Vanilla's mud bricks; no recipe makes Tinkers'", "minecraft:mud_bricks", "none"),
   merge("tconstruct", "tconstruct:mud_bricks_slab", "Mud Bricks Slab (Tinkers)", "block", 0, "Vanilla's", "minecraft:mud_brick_slab", "none"),
   merge("tconstruct", "tconstruct:mud_bricks_stairs", "Mud Bricks Stairs (Tinkers)", "block", 0, "Vanilla's", "minecraft:mud_brick_stairs", "none")],
 "tconstruct:crafting_station": [row("tconstruct", "tconstruct:crafting_station", "Crafting Station", "block", "-", "A second crafting table", change="cut", mech="datapack", rep="minecraft:crafting_table", notes="wave 3: one crafting table; the crafting-table leggings modifier takes a crafting table")],
 "apotheosis:ender_lead": [merge("apotheosis", "apotheosis:ender_lead", "Ender Lead (Apotheosis)", "item", 8, "Legacy copy; no recipe makes it", "apothic_enchanting:ender_lead", "none")],
 "parcool:hook": [row("parcool", "parcool:hook", "Hook", "item", "-", "A one-use step with no verb", change="cut", mech="datapack", rep="parcool:grappling_hook", notes="wave 3: folded, the grappling hook takes its 3 iron ingots directly")],
 "parcool:traceur_boots": [row("parcool", "parcool:traceur_boots", "Traceur's Boots", "item", "-", "Boots: all armor is Tinkers (Ian, wave 3)", change="cut", mech="datapack", rep="tconstruct:travelers_boots (feather falling)", notes="wave 3: recipe off; the gloves stay (hand Curios, no Tinkers piece does it)")],
}
NOTES = {"tconstruct:beetroot_soup_[bf]*": "kept: different job, the fluid form of the stew for smeltery melting and bowl casting",
         "tconstruct:mushroom_stew_[bf]*": "kept: different job, the fluid form of the stew for smeltery melting and bowl casting",
         "tconstruct:rabbit_stew_[bf]*": "kept: different job, the fluid form of the stew for smeltery melting and bowl casting",
         "tconstruct:spider_head": "kept: Tinkers is the head family (slime skull material); asks quark to merge supplementaries:spider_head here",
         "tconstruct:netherite_nugget": "kept: Tinkers survives (smeltery metal); asks decor to merge createdeco:netherite_nugget here",
         "tconstruct:cobalt_*": "kept: Tinkers survives (smeltery metal, full ore-to-block family); asks materials to merge chemlib:cobalt_ingot, _nugget, _metal_block here"}
out = []
for r in rows:
    if r["notes"].startswith("wave 3 consolidation") and r["item"] not in sum(([x["item"] for x in v] for v in REPL.values()), []):
        continue
    if r["item"] in REPL:
        out += REPL[r["item"]]
        continue
    if r["item"] in NOTES:
        r["notes"] = NOTES[r["item"]]
    if r["item"] == "parcool:grappling_hook*":
        r["gate"] = "Four iron ingots, two nuggets and string (the hook step folded in); Agility 60 to swing"
    out.append(r)
# dedupe exact items (re-run safety)
seen, final = set(), []
for r in out:
    k = (r["item"], r["change"], r["replaced_by"])
    if k in seen:
        continue
    seen.add(k); final.append(r)
if not any(r["item"] == "mechanic:tconstruct:mod_metals" for r in final):
    final.append(row("tconstruct", "mechanic:tconstruct:mod_metals", "Every kept mod metal as a Tinkers material", "mechanic", 1,
      "Zinc and andesite alloy (1), tin (1), wrought iron (4), nethersteel (5), pyrium (5), nickel, aluminum, invar (6), sky steel, biosteel, energite, prometheum (7), titanium, titanium alloy, tungsten (8), iridium (9) with traits",
      change="hook", mech="fork", rep="", notes="wave 3 (Ian): each mod's metals become Tinkers materials; Exile Tinkers materials (#6); merged metals ride their survivor"))
w = csv.DictWriter(open(P, "w", newline=""), fieldnames=F)
w.writeheader(); w.writerows(final)
print(len(final), "rows")
