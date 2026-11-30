#!/usr/bin/env python3
"""Drying racks in the stump's free 2x2, for every wood Twilight Forest makes a rack for.

    python3 mods/exile-core/tools/gen_drying_racks.py PATH/TO/twilightforest.jar

Twilight Forest's own rack is three slabs in a row, which needs the stump's paid third ring (and slabs are three planks
in a row too), so the camp station would come only after copper coins. This rewrites each rack recipe, at the same id,
into a 2x2 a player can make in the first hour: a stick and cordage over two planks of the wood. The wood is read from
Twilight Forest's slab ingredient (`<ns>:<wood>_slab` -> `<ns>:<wood>_planks`), so a rack for a new wood needs no edit
here. Recipes the datapack already switches off (the merged TF mangrove rack) are left alone. Output goes to the
progression datapack, which overrides the mod's recipes.
"""
import json, os, sys, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
OUT = os.path.join(ROOT, "datapacks/exile-progression/data/twilightforest/recipe/wood")
PREFIX = "data/twilightforest/recipe/wood/"


def switched_off(path):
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
            recipe = {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "group": "drying_rack",
                "pattern": ["SC", "PP"],
                "key": {
                    "S": {"tag": "c:rods/wooden"},
                    "C": {"tag": "exile_core:cordage"},
                    "P": {"item": slab[: -len("_slab")] + "_planks"},
                },
                "result": src["result"],
            }
            os.makedirs(OUT, exist_ok=True)
            with open(dest, "w") as f:
                json.dump(recipe, f, indent=2)
                f.write("\n")
            made += 1
    print(f"{made} drying rack recipes written to {os.path.relpath(OUT, ROOT)}")


if __name__ == "__main__":
    main(sys.argv[1])
