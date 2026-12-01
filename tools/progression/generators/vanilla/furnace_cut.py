#!/usr/bin/env python3
"""The furnace cut (docs/progression/vanilla-rework.md, sections 1 and 2; #410, #411).

The vanilla furnace and blast furnace are retired: kilns and Exile Core's Blast Furnace do their jobs. This writes the
recipe side into datapacks/exile-progression, idempotently:

- disables every recipe that makes a retired furnace (or the furnace minecart, which needs one);
- rewrites the smoker (the kitchen's oven) without a furnace in it;
- retargets every other recipe that takes a furnace: minecraft:furnace becomes exile_core:kiln_hatch and
  minecraft:blast_furnace becomes exile_core:blast_furnace. A recipe already overridden in the data pack is edited in
  place; otherwise the jar's recipe (from the content index) is copied and edited.

Usage: python3 tools/progression/generators/vanilla/furnace_cut.py --index DIR [--check]
"""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. A run on 30 Nov re-added 30 files recipe_rules.py folded.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/vanilla/furnace_cut.py")
import glob
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
PACK = os.path.join(ROOT, "datapacks", "exile-progression", "data")
SWAP = {"minecraft:furnace": "exile_core:kiln_hatch", "minecraft:blast_furnace": "exile_core:blast_furnace"}
DISABLE = [
    "minecraft:furnace", "minecraft:blast_furnace", "minecraft:furnace_minecart",
    "quark:building/crafting/furnaces/mixed_furnace", "quark:tweaks/crafting/utility/misc/furnace_minecart",
    "tconstruct:common/basalt_blast_furnace", "farmersdelight:salvaging/furnace_minecart",
]
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
SMOKER = {
    "type": "minecraft:crafting_shaped", "category": "misc",
    "pattern": ["LCL", "C C", "LCL"],
    "key": {"L": {"tag": "minecraft:logs"}, "C": {"tag": "c:cobblestones"}},
    "result": {"id": "minecraft:smoker", "count": 1},
}
# Melting a placed retired block back down is harmless; it isn't an ingredient.
IGNORE = {"tconstruct:smeltery/melting/metal/iron/ingot_5"}


def path(rid):
    ns, p = rid.split(":", 1)
    return os.path.join(PACK, ns, "recipe", p + ".json")


def load_index(d):
    recipes = {}
    for jf in glob.glob(os.path.join(d, "*.json")):
        with open(jf) as f:
            recipes.update({k: v for k, v in (json.load(f).get("recipes") or {}).items() if isinstance(v, dict)})
    return recipes


def swap(node):
    if isinstance(node, dict):
        return {k: (SWAP.get(v, v) if k in ("item", "id") and k != "result" else swap(v)) for k, v in node.items()}
    if isinstance(node, list):
        return [swap(v) for v in node]
    return node


def retarget(recipe):
    out = dict(recipe)
    for k, v in recipe.items():
        if k != "result":
            out[k] = swap(v)
    return out


def uses(recipe):
    body = {k: v for k, v in recipe.items() if k != "result"}
    s = json.dumps(body)
    return any(f'"{t}"' in s for t in SWAP)


def plan(index):
    want = {rid: OFF for rid in DISABLE}
    want["minecraft:smoker"] = SMOKER
    for rid, r in sorted(index.items()):
        if rid in want or rid in IGNORE:
            continue
        p = path(rid)
        current = None
        if os.path.exists(p):
            with open(p) as f:
                current = json.load(f)
            if current == OFF:
                continue
        base = current if current is not None else r
        if uses(base):
            want[rid] = retarget(base)
    return want


def main(argv):
    if "--index" not in argv:
        sys.exit(__doc__)
    want = plan(load_index(argv[argv.index("--index") + 1]))
    stale = []
    for rid, body in want.items():
        p = path(rid)
        text = json.dumps(body, indent=2) + "\n"
        if os.path.exists(p) and open(p).read() == text:
            continue
        stale.append(rid)
        if "--check" not in argv:
            os.makedirs(os.path.dirname(p), exist_ok=True)
            with open(p, "w") as f:
                f.write(text)
    for rid in stale:
        print(("stale " if "--check" in argv else "wrote ") + rid)
    print(f"{len(want)} recipes in the furnace cut, {len(stale)} {'stale' if '--check' in argv else 'written'}")
    return 1 if stale and "--check" in argv else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
