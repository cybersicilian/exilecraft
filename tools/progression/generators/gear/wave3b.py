"""Gear wave 3b (frameworks): run from the repo root after wave3_ledger.py. Idempotent."""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/gear.csv is kept by hand now. A run on 30 Nov changed 15 files (gear.csv 117+/117-).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/gear.csv"), "generators/gear/wave3b.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import csv, glob, json, os
ROOT = _REPO
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
R = {}
for f in glob.glob(_IDX + "/*.json"):
    d = json.load(open(f))
    def walk(d):
        R.update(d.get("recipes", {}))
        for s in d.get("jarjar", {}).values():
            walk(s)
    walk(d)
def w(rid, obj):
    ns, p = rid.split(":", 1)
    f = os.path.join(DP, ns, "recipe", p + ".json")
    os.makedirs(os.path.dirname(f), exist_ok=True)
    with open(f, "w") as h:
        json.dump(obj, h, indent=2); h.write("\n")
# Twilight yeti armor recycling (alpha yeti fur is cut; the coordinator wrote these first)
for part in ("boots", "chestplate", "helmet", "leggings"):
    w(f"tconstruct:tables/recycling/twilightforest/yeti_{part}", OFF)
# Potion fluid: Create's is the one; Tinkers' casting already reads #c:potion, so only the producers change
for rid, j in R.items():
    if rid.startswith("tconstruct:smeltery/entity_melting/") and isinstance(j.get("result"), dict) and j["result"].get("tag") == "c:potion":
        j = json.loads(json.dumps(j)); j["result"].pop("tag"); j["result"]["fluid"] = "create:potion"; w(rid, j)
# Ledger
P = os.path.join(ROOT, "docs/progression/ledger/gear.csv")
rows = list(csv.DictReader(open(P))); F = list(rows[0].keys())
out = []
for r in rows:
    if r["item"] == "fluid:tconstruct:potion":
        continue
    if r["item"] == "tconstruct:potion_bucket":
        r.update({"change": "merge", "mechanism": "datapack", "replaced_by": "create:potion",
                  "gate": "One potion fluid: Create's (alchemy mixes potions in basins)",
                  "notes": "wave 3b: Tinkers' bottle, arrow and tipping casts read #c:potion; its entity melting pours create:potion"})
        out.append(r)
        out.append(dict(zip(F, ["tconstruct", "fluid:tconstruct:potion", "Potion (Tinkers fluid)", "fluid", "3", "One potion fluid",
                                "", "", "", "merge", "datapack", "create:potion", "wave 3b (frameworks)"])))
        continue
    if r["item"] == "tconstruct:molten_pig_iron_*":
        r["notes"] = "wave 3b: when Exile Tinkers renames pig iron to cast iron (hook 2), this fluid becomes the one molten cast iron: frameworks adds it to c:molten_cast_iron, Big Cannons' merges into it, and the cast iron recipes switch to it"
    out.append(r)
wr = csv.DictWriter(open(P, "w", newline=""), fieldnames=F); wr.writeheader(); wr.writerows(out)
print(len(out), "rows")
