"""Gear wave 2 ledger patch: run after gen_ledger.py. Idempotent."""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/gear.csv is kept by hand now. A run on 30 Nov rewrote gear.csv (142+/141- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/gear.csv"), "generators/gear/wave2_ledger.py")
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
out = []
for r in rows:
    if r["notes"].startswith("wave2:"):
        continue  # re-run safety: drop rows this script added
    if r["item"] == "creategoggles:*_backtank*" and not any(x["item"] == "creategoggles:goggle_*_helmet" for x in rows):
        r = {"item": "creategoggles:*"}
    if r["item"] == "creategoggles:*":
        out += [
            row("creategoggles", "creategoggles:*_backtank*", "Goggle backtanks", "item", "-", "Vanilla chestplates with a backtank", change="cut", mech="datapack", rep="create:copper_backtank (Create's own)", notes="narrowed in wave 2 (was creategoggles:*) so the trim template is not cut"),
            row("creategoggles", "creategoggles:goggle_*_helmet", "Goggle helmets", "item", "-", "Vanilla helmets with goggles", change="cut", mech="datapack", rep="goggles trimmed onto a Tinkers helmet (smithing), then the Exile Tinkers goggles modifier (#6)", notes="narrowed in wave 2"),
            row("creategoggles", "creategoggles:module_goggle_unit", "Goggle module", "item", "-", "Module for the cut goggle helmets", change="cut", mech="datapack", rep="Exile Tinkers goggles modifier (#6)", notes="narrowed in wave 2"),
        ]
        continue
    if r["item"] in ("tconstruct:molten_steeleaf_[bf]*", "tconstruct:molten_steeleaf"):
        r["act"] = "4"; r["gate"] = r["gate"].replace("foundry", "smeltery") if "foundry" in r["gate"] else r["gate"]
    if r["item"] == "tconstruct:dagger":
        r["notes"] = "in #c:tools/knife (R12): the Tinkers knife for the cutting board and knife recipes"
    if r["item"] == "tconstruct:knightmetal_shard":
        r["act"] = "8"; r["gate"] = "Ender geode (End): late knightmetal beside Twilight's Act 5 ingot"
    out.append(r)
    if r["item"] == "tconstruct:knightmetal_shard":
        out.append(row("tconstruct", "tconstruct:knightmetal_cluster", "Knightmetal Cluster", "block", 8, "Ender geode (End); melts to molten knightmetal", notes="wave2: twilight (f) accepted as late knightmetal"))
trims = {"coast": (1, "shipwrecks"), "sentry": (1, "pillager outposts"), "vex": (2, "woodland mansions"),
         "dune": (3, "desert pyramids"), "wild": (3, "jungle temples"), "tide": (3, "ocean monuments (elder guardian)"),
         "wayfinder": (3, "trail ruins"), "raiser": (3, "trail ruins"), "shaper": (3, "trail ruins"), "host": (3, "trail ruins"),
         "bolt": (3, "trial chamber vaults"), "flow": (5, "ominous trial vaults"), "rib": (4, "nether fortresses"),
         "eye": (4, "strongholds"), "snout": (5, "bastions"), "ward": (6, "ancient cities"), "silence": (6, "ancient cities"),
         "spire": (8, "end city ships")}
for t, (a, where) in trims.items():
    out.append(row("minecraft", f"minecraft:{t}_armor_trim_smithing_template", f"{t.title()} Armor Trim", "item", a,
                   f"Loot in {where}; trims Tinkers armor (tconstruct:armor_trim_modifier)", "minecraft:smithing_table", notes="wave2: R12; duplication recipe stays vanilla (diamonds)"))
for m, a, g in (("iron", 1, "Dungeon and structure loot"), ("golden", 2, "Structure loot"), ("diamond", 6, "Structure loot, the act of diamonds")):
    out.append(row("minecraft", f"minecraft:{m}_horse_armor", f"{m.title()} Horse Armor", "item", a, g + "; mount armor, not player gear (Tinkers has none)", notes="wave2: R12, like leather horse armor"))
for m, a, s, lv in (("lead", 2, "tconstruct:smeltery_controller", 10), ("bronze", 3, "tconstruct:smeltery_controller", 15), ("steel", 4, "tconstruct:foundry_controller", 22)):
    out.append(row("tconstruct", f"mechanic:tconstruct:material/{m}", f"Tinkers {m} material", "mechanic", a, f"#c:ingots/{m}; Materials tab act {a}", s, "smithing", lv, notes="wave2: materials request (cast iron is mechanic:tconstruct:cast_iron)"))
out.append(row("tconstruct", "mechanic:tconstruct:withering", "Withering modifier", "mechanic", 7, "A wither skeleton skull (minecraft:wither_skeleton_skull) at the tinker station", "tconstruct:tinker_station", "smithing", 46, "keep", "datapack", "", "wave2: R3; Exile Tinkers modifier (exile_tinkers:withering, #928): hits wither the target, armor counters with wither and is immune to it. Was the Harbinger's witherite until L_Ender's Cataclysm left the pack (Nov 29)"))
out.append(row("tconstruct", "mechanic:tconstruct:mining_tier_8", "Act 8 mining tier", "mechanic", 8, "A Tinkers tier above netherite for platinum, ilmenite and spodumene", "", "mining", 55, "hook", "fork", "", "wave2: vanilla and late-tech request; Exile Tinkers tier tag (#6)"))
w = csv.DictWriter(open(P, "w", newline=""), fieldnames=F)
w.writeheader(); w.writerows(out)
print(len(out), "rows")
