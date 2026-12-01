#!/usr/bin/env python3
"""Redstone runs on electricity (Ian, 2026-11-29): cut the vanilla redstone machines that have a Create counterpart and
rewrite every recipe that used them.

    python3 tools/progression/generators/vanilla/redstone_electric.py [--index DIR] [--check]

Reads the effective recipes (jars plus the data pack, via world.py), then for each enabled recipe:
  - it makes a cut block                      -> disabled
  - it is a melting recipe listing a cut block -> the block leaves the list (disabled if the list empties)
  - it needs a cut block                       -> the block is swapped for its counterpart (SWAP)
Plus the uncrafting of the Block of Redstone (`minecraft:redstone`), so a spent cell stays spent.
Idempotent: a second run writes nothing. `--check` writes nothing and fails if anything would change.
"""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. A run on 30 Nov changed 8 files.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/vanilla/redstone_electric.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", "..", "..", ".."))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression"))
import world  # noqa: E402

DATAPACK = os.path.join(ROOT, "datapacks", "exile-progression", "data")
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}

# What does each cut block's job, as an ingredient. Bulbs have no consumers outside their own family.
SWAP = {
    "minecraft:piston": {"item": "create:mechanical_piston"},
    "minecraft:sticky_piston": {"item": "create:sticky_mechanical_piston"},
    "minecraft:dispenser": {"item": "create:deployer"},
    "minecraft:dropper": {"item": "create:andesite_funnel"},
    "minecraft:observer": {"item": "create:content_observer"},
    "minecraft:redstone_lamp": {"item": "minecraft:glowstone"},
}
BULBS = [f"minecraft:{w}{a}copper_bulb" for w in ("", "waxed_") for a in ("", "exposed_", "weathered_", "oxidized_")]
CUT = set(SWAP) | set(BULBS)
# Create's smart observer is made from an observer; it takes redstone dust instead (the electron tube stays).
SPECIAL = {"create:crafting/logistics/content_observer": {"minecraft:observer": {"tag": "c:dusts/redstone"}}}
ALSO_OFF = ["minecraft:redstone", "minecraft:crafter"]  # Block of Redstone -> 9 dust; the crafter is cut for Create's (#959)
RESULT_KEYS = ("result", "results", "output", "outputs")


def ids_in(o):
    if isinstance(o, dict):
        for k in ("item", "id"):
            if isinstance(o.get(k), str):
                yield o[k]
        for k, v in o.items():
            if k != "neoforge:conditions":
                yield from ids_in(v)
    elif isinstance(o, list):
        for v in o:
            yield from ids_in(v)
    elif isinstance(o, str):
        yield o


def makes_cut(j):
    return any(i in CUT for k in RESULT_KEYS if k in j for i in ids_in(j[k]))


def swap(o, table):
    if isinstance(o, dict):
        if o.get("item") in table:  # keep count and the like
            return {**{k: v for k, v in o.items() if k != "item"}, **table[o["item"]]}
        return {k: (v if k in RESULT_KEYS else swap(v, table)) for k, v in o.items()}
    if isinstance(o, list):
        return [swap(v, table) for v in o]
    return o


def drop_from_melting(j):
    ing = j.get("ingredient")
    if not isinstance(ing, list):
        return None
    kept = [e for e in ing if not (isinstance(e, dict) and e.get("item") in CUT)]
    if len(kept) == len(ing):
        return None
    return dict(j, ingredient=kept) if kept else OFF


def plan(w):
    out = {}
    for rid, j in sorted(w.recipes.items()):
        if not isinstance(j, dict) or not w.enabled(j):
            continue
        if rid in ALSO_OFF or makes_cut(j):
            out[rid] = OFF
            continue
        if "melting" in str(j.get("type", "")):
            new = drop_from_melting(j)
            if new is not None:
                out[rid] = new
            continue
        uses = {i for k, v in j.items() if k not in RESULT_KEYS for i in ids_in(v)} & CUT
        if uses:
            out[rid] = swap(j, {**SWAP, **SPECIAL.get(rid, {})})
    return out


def path_of(rid):
    ns, p = rid.split(":", 1)
    return os.path.join(DATAPACK, ns, "recipe", p + ".json")


def main(argv):
    idx = argv[argv.index("--index") + 1] if "--index" in argv else _IDX
    changes = plan(world.load(idx))
    stale = []
    for rid, body in changes.items():
        p = path_of(rid)
        text = json.dumps(body, indent=2) + "\n"
        if os.path.exists(p) and open(p).read() == text:
            continue
        stale.append(rid)
        if "--check" not in argv:
            os.makedirs(os.path.dirname(p), exist_ok=True)
            open(p, "w").write(text)
    verb = "would change" if "--check" in argv else "wrote"
    print(f"{len(changes)} recipes in scope; {verb} {len(stale)}")
    for rid in stale:
        print("  " + rid)
    return 1 if "--check" in argv and stale else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
