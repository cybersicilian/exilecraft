#!/usr/bin/env python3
"""Food family, wave 4 (29 Nov 2026): Vinery (#572), Ocean's Delight (#577), Alex's Mobs and Alex's Caves Continued
Delight (#575), plus two Create Cafe recipe holes (lavender and grape tea).

    python3 tools/progression/generators/food/build_food_delights.py --index DIR

Writes the data pack files of vinery, oceansdelight, amcdelight, accdelight (and four createcafe recipes), their
Exile Core foods/skill_xp/furniture files, their configs, and replaces those four mods' rows in
docs/progression/ledger/food.csv (other rows are kept as they are). Safe to re-run. The data is in delights_data.py.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/food.csv is kept by hand now. A run on 30 Nov changed 51 files (2595+/2641- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/food.csv"), "generators/food/build_food_delights.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import csv, copy, json, os, sys
sys.path.insert(0, os.path.dirname(__file__))
import delights_data as D

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
IDX = sys.argv[sys.argv.index("--index") + 1] if "--index" in sys.argv else _IDX
DP = ROOT + "/datapacks/exile-progression/data/"
CORE = ROOT + "/mods/exile-core/src/main/resources/data/exile_core/exile/"
LEDGER = ROOT + "/docs/progression/ledger/food.csv"
JARS = {"vinery": "letsdo-vinery-neoforge-1.5.6.json", "oceansdelight": "oceansdelight-neoforge-1.0.4-1.21.1.json",
        "amcdelight": "amcdelight-1.0.1-neoforge+1.21.1.json", "accdelight": "accdelight-1.0.0-neoforge+1.21.1.json",
        "createcafe": "createcafe-1.4.3.json"}
IX = {ns: json.load(open(os.path.join(IDX, j))) for ns, j in JARS.items()}
MODS = ("vinery", "oceansdelight", "amcdelight", "accdelight")
D.init(IX)


def recipe(rid):
    return IX[rid.split(":")[0]]["recipes"].get(rid)


def name(i):
    ns, p = i.split(":", 1)
    L = IX.get(ns, {}).get("lang", {})
    return L.get(f"item.{ns}.{p}") or L.get(f"block.{ns}.{p}") or ""


WRITTEN, MISSING = [], []


def wj(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    WRITTEN.append(path)


def rpath(rid):
    ns, p = rid.split(":")
    return DP + f"{ns}/recipe/{p}.json"


def remove(rid):
    if recipe(rid) is None:
        MISSING.append(rid)
        return
    wj(rpath(rid), {"neoforge:conditions": [{"type": "neoforge:false"}]})


def replace(rid, obj):
    if recipe(rid) is None:
        MISSING.append(rid)
        return
    wj(rpath(rid), obj)


def sub(obj, pairs):
    """Swap ingredient or result values: pairs of (old json fragment, new json fragment) as dicts."""
    s = json.dumps(obj)
    for old, new in pairs:
        s = s.replace(json.dumps(old)[1:-1], json.dumps(new)[1:-1])
    return json.loads(s)


def rewrite(rid, pairs, drop_conditions=False, **set_keys):
    r = copy.deepcopy(recipe(rid))
    if r is None:
        MISSING.append(rid)
        return
    r = sub(r, pairs)
    if drop_conditions:
        r.pop("neoforge:conditions", None)
    r.update(set_keys)
    replace(rid, r)


# ------------------------------------------------------------------ recipes
for rid in D.REMOVE:
    remove(rid)
for rid, pairs in D.REWRITE.items():
    rewrite(rid, pairs)
for rid, (pairs, keys) in D.REWRITE_EXTRA.items():
    rewrite(rid, pairs, drop_conditions=keys.pop("_drop_conditions", False), **keys)
for rid, obj in D.REPLACE.items():
    replace(rid, obj)
# Vinery worldgen: Dynamic Trees owns trees (#572); the wild grape bushes stay
for bm in D.BIOME_MODIFIERS_OFF:
    wj(DP + f"vinery/neoforge/biome_modifier/{bm}.json", {"type": "neoforge:none"})

# ------------------------------------------------------------------ Exile Core data
for mod in MODS:
    foods = {k: v for k, v in D.FOODS.items() if k.startswith(mod + ":")}
    wj(CORE + f"foods/{mod}.json", foods)
wj(CORE + "skill_xp/vinery.json", D.SKILL_XP_VINERY)
wj(CORE + "furniture/vinery.json", D.FURNITURE_VINERY)

# ------------------------------------------------------------------ configs
for path, text in D.CONFIGS.items():
    full = ROOT + "/pack/config/" + path
    with open(full, "w") as f:
        f.write(text)
    WRITTEN.append(full)

# ------------------------------------------------------------------ ledger
with open(LEDGER, newline="", encoding="utf-8") as f:
    rd = csv.DictReader(f)
    cols = rd.fieldnames
    old = [r for r in rd]
keep = []
for r in old:
    if r["mod"] in MODS:
        continue
    if r["item"] in D.CAFE_ROW_EDITS:
        r.update(D.CAFE_ROW_EDITS[r["item"]])
    keep.append(r)
new = []
for row in D.rows():
    if not row.get("name") and "*" not in row["item"] and ":" in row["item"] and not row["item"].startswith(("mob:", "mechanic:", "recipe:", "config:", "effect:", "loot:", "structure:", "fluid:")):
        row["name"] = name(row["item"])
    new.append({c: str(row.get(c, "")) for c in cols})
with open(LEDGER, "w", newline="", encoding="utf-8") as f:
    w = csv.DictWriter(f, fieldnames=cols, lineterminator="\r\n")
    w.writeheader()
    w.writerows(keep + new)

# ------------------------------------------------------------------ report
print(f"{len(WRITTEN)} files written; {len(new)} ledger rows for {', '.join(MODS)}")
if MISSING:
    print("MISSING recipe ids (not in the index):", MISSING)
    sys.exit(1)
