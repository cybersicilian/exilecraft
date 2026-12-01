#!/usr/bin/env python3
"""Act 0 thinning (docs/progression/vanilla-rework.md, section 6; #415).

Moves vanilla's decorative colour crafts behind an Act 1 machine, writing into datapacks/exile-progression
idempotently:

- concrete powder: four sand, four gravel and a dye in a Create mixer make eight; the crafting recipe is off;
- stained glass: eight glass and a dye in a Create mixer make eight; the crafting recipe is off (panes are still
  crafted from stained glass);
- banners: six wool, a stick and an iron nugget, until the exile loom weaves them from cloth (#20).

Glazed terracotta needs no recipe here: Exile Core's kiln rules fire it only in a built kiln (exile/kiln/pack.json).

Usage: python3 tools/progression/generators/vanilla/act0_thinning.py [--check]
"""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data/minecraft is kept by hand now. A run on 30 Nov re-added 32 files recipe_rules.py folded.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data/minecraft"), "generators/vanilla/act0_thinning.py")
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
PACK = os.path.join(ROOT, "datapacks", "exile-progression", "data")
COLOURS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
           "purple", "blue", "brown", "green", "red", "black"]
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
NOTE = "Act 0 thinning (docs/progression/vanilla-rework.md section 6, #415): "
CREATE = [{"type": "neoforge:mod_loaded", "modid": "create"}]


def files():
    for c in COLOURS:
        dye = {"tag": f"c:dyes/{c}"}
        yield f"minecraft/recipe/{c}_concrete_powder.json", {"_comment": NOTE + "concrete powder is mixed in a Create mixer.", **OFF}
        yield f"minecraft/recipe/{c}_stained_glass.json", {"_comment": NOTE + "glass is stained in a Create mixer.", **OFF}
        yield f"exile_core/recipe/mixing/{c}_concrete_powder.json", {
            "_comment": NOTE + "replaces the crafting recipe.", "neoforge:conditions": CREATE, "type": "create:mixing",
            "ingredients": [dye] + [{"item": "minecraft:sand"}] * 4 + [{"item": "minecraft:gravel"}] * 4,
            "results": [{"id": f"minecraft:{c}_concrete_powder", "count": 8}]}
        yield f"exile_core/recipe/mixing/{c}_stained_glass.json", {
            "_comment": NOTE + "replaces the crafting recipe.", "neoforge:conditions": CREATE, "type": "create:mixing",
            "ingredients": [dye] + [{"item": "minecraft:glass"}] * 8,
            "results": [{"id": f"minecraft:{c}_stained_glass", "count": 8}]}
        yield f"minecraft/recipe/{c}_banner.json", {
            "_comment": NOTE + "an iron nugget fastens the cloth to its pole, until the exile loom weaves banners (#20).",
            "type": "minecraft:crafting_shaped", "category": "misc", "group": "banner",
            "key": {"#": {"item": f"minecraft:{c}_wool"}, "|": {"item": "minecraft:stick"}, "n": {"tag": "c:nuggets/iron"}},
            "pattern": ["###", "###", "n| "], "result": {"id": f"minecraft:{c}_banner", "count": 1}}


def main():
    check = "--check" in sys.argv
    stale = []
    for rel, obj in files():
        path = os.path.join(PACK, rel)
        text = json.dumps(obj, indent=2) + "\n"
        old = open(path).read() if os.path.exists(path) else None
        if old == text:
            continue
        stale.append(rel)
        if not check:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "w") as f:
                f.write(text)
    print(("stale: " if check else "wrote: ") + str(len(stale)))
    if check and stale:
        sys.exit(1)


if __name__ == "__main__":
    main()
