#!/usr/bin/env python3
"""Drying racks in the stump's free 2x2, for every wood Twilight Forest makes a rack for, and every other pack wood.

    python3 mods/exile-core/tools/gen_drying_racks.py PATH/TO/twilightforest.jar [--index CONTENT_INDEX]

Twilight Forest's own rack is three slabs in a row, which needs the stump's paid third ring (and slabs are three planks
in a row too), so the camp station would come only after copper coins. This rewrites each rack recipe, at the same id,
into a 2x2 a player can make in the first hour: a stick and cordage over two planks of the wood. The wood is read from
Twilight Forest's slab ingredient (`<ns>:<wood>_slab` -> `<ns>:<wood>_planks`), so a rack for a new wood needs no edit
here. Recipes the datapack already switches off (the merged TF mangrove rack) are left alone. Output goes to the
progression datapack, which overrides the mod's recipes.

Every other wood gets its rack from Every Compat's Twilight Forest module (`everycomp:tf/<mod>/<wood>_drying_rack`), whose
recipe copies TF's three slabs. With --index (a content index, tools/progression/index_jars.py) this writes the same 2x2
for each pack wood (a `<wood>_planks` with a `<wood>_log` or `_stem` beside it) under `exile_core:drying_rack/`, each
behind an item_exists condition on the rack, and a recipe rule removes Every Compat's own rack recipes (#832).
"""
import glob, json, os, sys, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
OUT = os.path.join(ROOT, "datapacks/exile-progression/data/twilightforest/recipe/wood")
PREFIX = "data/twilightforest/recipe/wood/"
EC_OUT = os.path.join(ROOT, "datapacks/exile-progression/data/exile_core/recipe/drying_rack")
EC_RULE = os.path.join(ROOT, "datapacks/exile-progression/data/exile_core/exile/recipe_rules/drying_racks.json")
# Woods with their own rack already (vanilla and TF's, rewritten above), and Every Compat's own blocks.
SKIP_NS = {"minecraft", "twilightforest", "everycomp", "chipped"}


def rack(planks, result):
    return {"type": "minecraft:crafting_shaped", "category": "misc", "group": "drying_rack", "pattern": ["SC", "PP"],
            "key": {"S": {"tag": "c:rods/wooden"}, "C": {"tag": "exile_core:cordage"}, "P": {"item": planks}},
            "result": {"count": 1, "id": result}}


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def pack_woods(index):
    """(mod, wood) for every pack planks item whose log or stem the same mod registers."""
    items = set()
    for f in glob.glob(os.path.join(index, "*.json")):
        try:
            items |= set(json.load(open(f)).get("items", []))
        except ValueError:
            continue
    woods = set()
    for i in items:
        ns, path = i.split(":", 1)
        if ns in SKIP_NS or not path.endswith("_planks"):
            continue
        wood = path[: -len("_planks")]
        if f"{ns}:{wood}_log" in items or f"{ns}:{wood}_stem" in items:
            woods.add((ns, wood))
    return sorted(woods)


def every_compat_racks(index):
    for old in glob.glob(os.path.join(EC_OUT, "**", "*.json"), recursive=True):
        os.remove(old)
    woods = pack_woods(index)
    for ns, wood in woods:
        result = f"everycomp:tf/{ns}/{wood}_drying_rack"
        recipe = {"neoforge:conditions": [{"type": "neoforge:item_exists", "item": result}], **rack(f"{ns}:{wood}_planks", result)}
        write(os.path.join(EC_OUT, ns, wood + ".json"), recipe)
    write(EC_RULE, {"_comment": "gen_drying_racks.py (#832): Every Compat's racks copy TF's three slabs; "
                                "exile_core:drying_rack/* makes each in the stump's 2x2 instead.",
                    "remove": ["everycomp:tf/*_drying_rack"]})
    print(f"{len(woods)} Every Compat rack recipes written to {os.path.relpath(EC_OUT, ROOT)}")


TF_RULES = os.path.join(ROOT, "datapacks/exile-progression/data/exile_core/exile/recipe_rules/progression/twilightforest.json")


def switched_off(path):
    rule_id = "twilightforest:wood/" + os.path.basename(path)[: -len(".json")]
    if os.path.exists(TF_RULES) and rule_id in json.load(open(TF_RULES)).get("remove", []):
        return True  # folded into a recipe rule (the merged TF mangrove rack)
    if not os.path.exists(path):
        return False
    conds = json.load(open(path)).get("neoforge:conditions", [])
    return any(c.get("type") == "neoforge:false" for c in conds)


def main(jar):
    made = 0
    with zipfile.ZipFile(jar) as z:
        for name in sorted(z.namelist()):
            if not (name.startswith(PREFIX) and name.endswith("_drying_rack.json")):
                continue
            src = json.loads(z.read(name))
            slab = src["key"]["-"]["item"]
            assert slab.endswith("_slab"), (name, slab)
            dest = os.path.join(OUT, os.path.basename(name))
            if switched_off(dest):
                continue
            write(dest, rack(slab[: -len("_slab")] + "_planks", src["result"]["id"]))
            made += 1
    print(f"{made} drying rack recipes written to {os.path.relpath(OUT, ROOT)}")


if __name__ == "__main__":
    main(sys.argv[1])
    if "--index" in sys.argv:
        every_compat_racks(sys.argv[sys.argv.index("--index") + 1])
