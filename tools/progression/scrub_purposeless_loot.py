#!/usr/bin/env python3
"""Loot that has no purpose goes away (Ian, 2026-12-01): no chest, archaeology, mob or gameplay table rolls an item the
purpose audit finds no job for.

    python3 tools/progression/scrub_purposeless_loot.py [--run PACK_RUN] [--check]

A post-pass like scrub_gear_loot.py, run after the family generators (regen.sh runs it). The list is
purpose_flags.json beside this file, written by check_purpose.py: every live item nothing uses (no recipe takes it, no
use tag, no system reads it, no `verb:` ledger note). An item whose ledger row is an explicit `keep` stays (someone
settled it; give the row a `verb:` note and the audit stops flagging it). Container tables (chests, barrels,
archaeology, pots, supply crates) also lose found-loot filler, loot_filler.json: things the world hands out anywhere
(cobblestone, sand, cobwebs, poppies, rotten flesh), so finding them advances nothing. Every other flagged item's entries are
removed from the effective loot tables (the pack-run jars' tables with the data pack's over them), so the pool's other
entries take its share; a pool left with no entries goes, and a table left with no pools is written empty.

Left alone: block tables (a block breaking is not loot) and mob-equipment tables (`minecraft:equipment`).
structure_loot.py applies the same list through gen_loot's rules, so a rebuild of the structure tables agrees.
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, os.path.join(ROOT, "tools/pack-audit"))
import no_vanilla_gear as audit  # noqa: E402

DP = os.path.join(ROOT, "datapacks/exile-progression/data")
FLAGS = os.path.join(HERE, "purpose_flags.json")
FILLER = os.path.join(HERE, "loot_filler.json")
FOUND = ("chest", "archaeology", "archaelogy", "pot", "barrel", "crate", "supply", "treasure", "vault")
SKIP_TYPES = {"minecraft:block", "minecraft:equipment"}


def purposeless(path: str = FLAGS) -> set:
    """The item ids loot may not roll: flagged by the purpose audit and not an explicit ledger keep."""
    if not os.path.exists(path):
        return set()
    with open(path, encoding="utf-8") as f:
        return {i for i, f_ in json.load(f).items() if f_.get("change") != "keep"}


def filler(path: str = FILLER) -> set:
    """Found-loot filler: ids the world hands out anywhere, cut from container tables only (loot_filler.json)."""
    if not os.path.exists(path):
        return set()
    with open(path, encoding="utf-8") as f:
        return set(json.load(f)["items"])


def is_found(tid: str, table: dict) -> bool:
    """A container's table (chest, barrel, archaeology, pot, supply crate), not a mob's or a gameplay one."""
    path = tid.split(":", 1)[1]
    return table.get("type") in ("minecraft:chest", "minecraft:archaeology") or \
        (not path.startswith(("entities/", "entity/")) and any(k in path for k in FOUND))


def scrub(o, drop: set):
    """A copy of `o` without item entries naming a dropped id; returns (copy, number removed)."""
    if isinstance(o, list):
        out, n = [], 0
        for x in o:
            if isinstance(x, dict) and x.get("type") in ("minecraft:item", "item") and x.get("name") in drop:
                n += 1
                continue
            y, k = scrub(x, drop)
            out.append(y)
            n += k
        return out, n
    if not isinstance(o, dict):
        return o, 0
    changed, total = {}, 0
    for k, v in o.items():
        changed[k], n = scrub(v, drop)
        total += n
    if total and isinstance(changed.get("pools"), list):  # a pool with nothing left to roll goes
        changed["pools"] = [p for p in changed["pools"] if not isinstance(p, dict) or p.get("entries") != []]
    if total and changed.get("type") in ("minecraft:alternatives", "minecraft:group", "minecraft:sequence") \
            and changed.get("children") == []:
        changed = {"type": "minecraft:empty"}
    return changed, total


def main(argv):
    run = argv[argv.index("--run") + 1] if "--run" in argv else os.path.join(ROOT, "pack-run")
    drop, junk = purposeless(), filler()
    if not drop:
        print(f"no purpose flags ({os.path.relpath(FLAGS, ROOT)}): run check_purpose.py first", file=sys.stderr)
    written = []
    for tid, table in sorted(audit.loot_tables(run).items()):
        if audit.disabled(table) or table.get("type") in SKIP_TYPES or "/blocks/" in f"/{tid.split(':', 1)[1]}":
            continue
        new, n = scrub(table, drop | junk if is_found(tid, table) else drop)
        if not n:
            continue
        ns, path = tid.split(":", 1)
        written.append(f"{tid}: {n}")
        if "--check" not in argv:
            p = os.path.join(DP, ns, "loot_table", path + ".json")
            os.makedirs(os.path.dirname(p), exist_ok=True)
            with open(p, "w", encoding="utf-8") as f:
                json.dump(new, f, indent=2)
                f.write("\n")
    print("\n".join(written) if written else "OK: no loot table rolls an item with no purpose")
    print(f"{len(written)} tables {'would change' if '--check' in argv else 'written'}", file=sys.stderr)
    return 1 if written and "--check" in argv else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
