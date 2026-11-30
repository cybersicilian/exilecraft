#!/usr/bin/env python3
"""Beverages are fluids: one table row per drink becomes its spout, drain and keg recipes.

    python3 tools/beverages/gen_beverages.py            write the recipes
    python3 tools/beverages/gen_beverages.py --check    exit 1 if the written recipes are stale
    python3 tools/beverages/gen_beverages.py --scan JAR_OR_DIR...   refresh shipped.json from the pack's jars

The table is Exile Core's data, mods/exile-core/src/main/resources/data/exile_core/exile/beverages/*.json
(drink item -> fluid, mB per serving, container, optional "drain": false and "keg": false). For every row this writes,
under
data/exile_core/recipe/beverage/ in Exile Core's resources:
  - filling/<ns>/<item>.json   create:filling: container + the serving of fluid -> the drink (a spout or basin)
  - emptying/<ns>/<item>.json  create:emptying: the drink -> container + the fluid (an item drain); not when drain is false
  - pouring/<ns>/<item>.json   brewinandchewin:keg_pouring: the keg serves the same amount a spout fills; not when
                               keg is false (soups: a keg brews, a tank holds stew)
Each recipe carries neoforge:mod_loaded conditions for the mods it names, so a missing mod only skips it. A recipe
some mod (or the pack's exile-progression data pack) already ships for that drink is skipped: shipped.json beside
this script lists them, rebuilt by --scan from the jars with the data pack's overrides on top. A new drink is one row.
"""
import json
import os
import sys
import zipfile
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
RES = REPO / "mods/exile-core/src/main/resources/data/exile_core"
TABLE = RES / "exile/beverages"
OUT = RES / "recipe/beverage"
SHIPPED = Path(__file__).with_name("shipped.json")
DATAPACK = REPO / "datapacks/exile-progression/data"
sys.path.insert(0, str(REPO / "tools/progression"))
import recipe_rules  # noqa: E402  (removals Exile Core applies from rule files)
OURS = "data/exile_core/recipe/beverage/"
BUILTIN = {"minecraft", "exile_core", "c", "neoforge"}
KINDS = {"create:filling": "filling", "create:emptying": "emptying", "brewinandchewin:keg_pouring": "pouring"}


def to_json(data):
    return json.dumps(data, indent=2) + "\n"


def table():
    rows = {}
    for f in sorted(TABLE.glob("*.json")):
        rows.update(json.loads(f.read_text()))
    return rows


def conditions(owner, *ids):
    mods = sorted({owner} | {i.split(":")[0] for i in ids} - BUILTIN)
    return [{"type": "neoforge:mod_loaded", "modid": m} for m in mods]


def recipes(drink, row):
    """kind -> recipe body for one row."""
    fluid, mb, cont = row["fluid"], row["mb"], row["container"]
    out = {"filling": {
        "neoforge:conditions": conditions("create", drink, fluid, cont), "type": "create:filling",
        "ingredients": [{"item": cont}, {"type": "neoforge:single", "amount": mb, "fluid": fluid}],
        "results": [{"id": drink}]}}
    if row.get("drain", True):
        out["emptying"] = {
            "neoforge:conditions": conditions("create", drink, fluid, cont), "type": "create:emptying",
            "ingredients": [{"item": drink}], "results": [{"id": cont}, {"amount": mb, "id": fluid}]}
    pour = {"neoforge:conditions": conditions("brewinandchewin", drink, fluid, cont),
            "type": "brewinandchewin:keg_pouring", "fluid": {"amount": mb, "id": fluid},
            "container": {"count": 1, "id": cont}, "output": {"count": 1, "id": drink}, "strict": False,
            "unit": "millibuckets"}
    if not row.get("drain", True):
        pour["can_fill"] = False
    if row.get("keg", True):
        out["pouring"] = pour
    return out


def outputs():
    shipped = json.loads(SHIPPED.read_text()) if SHIPPED.exists() else {}
    files = {}
    for drink, row in sorted(table().items()):
        ns, path = drink.split(":")
        for kind, body in recipes(drink, row).items():
            if drink not in shipped.get(kind, []):
                files[OUT / kind / ns / f"{path}.json"] = to_json(body)
    return files


# ---- --scan: what the pack's mods already ship ----

def _items(node):
    """Every item id named in an ingredient or result (compound and list ingredients included)."""
    if isinstance(node, list):
        return set().union(*map(_items, node)) if node else set()
    if not isinstance(node, dict):
        return set()
    found = {node[k] for k in ("item", "id") if isinstance(node.get(k), str) and "amount" not in node}
    for k in ("item", "ingredients", "ingredient"):
        if isinstance(node.get(k), (dict, list)):
            found |= _items(node[k])
    return found


def made_by(body):
    """(kind, drink items) a filling or keg pouring recipe makes, or an emptying recipe takes; None otherwise."""
    kind = KINDS.get(body.get("type"))
    if kind == "filling":
        return kind, _items((body.get("results") or [{}])[:1])
    if kind == "emptying":
        return kind, _items((body.get("ingredients") or [{}])[:1])
    if kind == "pouring":
        return kind, _items(body.get("output") or {})
    return None


def jar_recipes(path):
    """path in a jar or folder (data/<ns>/recipe/...) -> recipe body."""
    found = {}
    if os.path.isdir(path):
        for jar in sorted(Path(path).glob("*.jar")):
            found.update(jar_recipes(str(jar)))
        return found
    with zipfile.ZipFile(path) as z:
        for n in z.namelist():
            if n.startswith("data/") and "/recipe/" in n and n.endswith(".json") and not n.startswith(OURS):
                try:
                    found[n] = json.loads(z.read(n))
                except ValueError:
                    pass
    return found


def scan(paths):
    found = {}
    for p in paths:
        found.update(jar_recipes(p))
    for f in DATAPACK.rglob("*.json"):   # the pack's data pack overrides the jars at the same path
        rel = "data/" + f.relative_to(DATAPACK).as_posix()
        if "/recipe/" in rel:
            found[rel] = json.loads(f.read_text())
    shipped = {k: set() for k in KINDS.values()}
    rules = recipe_rules.load()
    for rel, body in found.items():
        parts = rel.split("/")   # data/<ns>/recipe/<path>.json
        if not isinstance(body, dict) or {"type": "neoforge:false"} in body.get("neoforge:conditions", []) \
                or rules.removes(parts[1] + ":" + "/".join(parts[3:])[:-5], body):
            continue
        made = made_by(body)
        if made:
            shipped[made[0]] |= made[1]
    drinks = set(table())
    data = {"_comment": "Drinks whose recipe of each kind a pack mod or the data pack already ships; written by "
                        "gen_beverages.py --scan. Only drinks in the beverage table are kept."}
    data.update({k: sorted(v & drinks) for k, v in sorted(shipped.items())})
    SHIPPED.write_text(to_json(data))
    print(f"wrote {SHIPPED.relative_to(REPO)}: " + ", ".join(f"{k} {len(data[k])}" for k in sorted(shipped)))


def main(argv):
    if "--scan" in argv:
        scan(argv[argv.index("--scan") + 1:])
        return 0
    files = outputs()
    existing = set(OUT.rglob("*.json")) if OUT.exists() else set()
    if "--check" in argv:
        stale = [p for p, text in files.items() if not p.exists() or p.read_text() != text]
        stale += sorted(existing - set(files))
        for p in stale:
            print(f"stale: {p.relative_to(REPO)}")
        print("up to date" if not stale else "run tools/beverages/gen_beverages.py")
        return 1 if stale else 0
    for p in existing - set(files):
        p.unlink()
    for p, text in files.items():
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text)
    print(f"wrote {len(files)} beverage recipes for {len(table())} drinks under {OUT.relative_to(REPO)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
