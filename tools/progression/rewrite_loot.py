#!/usr/bin/env python3
"""Rewrite loot tables read from local files with the structure-loot rules, without the content index.

    python3 tools/progression/rewrite_loot.py ACT NS:PATH=FILE [NS:PATH=FILE ...]

Each FILE is a mod's own loot table (from its jar). It is rewritten for ACT with the rules in
generators/bosses/gen_loot.py (no vanilla gear, emeralds to coins at the act's rate, paid by worth, enchantments stripped, no XP bottles,
items of later acts to the act's signature materials) and written to
datapacks/exile-progression/data/NS/loot_table/PATH.json. Prints what changed in each table.
Use it for a mod added after the index was built; gen_loot.py itself stays the record for the mods it lists.

Superseded for structure tables (2026-11-29): tools/progression/structure_loot.py rebuilds every chest, archaeology,
pot and spawner table in the installed pack by the ring or dimension it stands in. This tool refuses those tables
(structure_tables.skip, #726) and names them; use it for mob, block and gameplay tables.
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "generators", "bosses"))
import gen_loot as G  # noqa: E402  (its rules only; main() needs the index and is not called)
sys.path.insert(0, HERE)
from structure_tables import skip  # noqa: E402

DP = os.path.join(os.path.dirname(os.path.dirname(HERE)), "datapacks", "exile-progression", "data")


def rewrite(act: int, tid: str, src: str) -> list[str]:
    ns, path = tid.split(":", 1)
    tbl = json.load(open(src))
    if skip(tid, tbl):
        return ["skipped: a structure table, structure_loot.py's"]
    ctx = G.Ctx(act, tid)
    out = G.rewrite_table(tbl, ctx)
    dest = os.path.join(DP, ns, "loot_table", path + ".json")
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    with open(dest, "w") as f:
        json.dump(out, f, indent=2)
        f.write("\n")
    return sorted(set(ctx.changes))


def main(argv: list[str]) -> int:
    if len(argv) < 2 or not argv[0].isdigit():
        print(__doc__.strip().splitlines()[2].strip()); return 2
    act = int(argv[0])
    for arg in argv[1:]:
        tid, src = arg.split("=", 1)
        print(f"{tid} (act {act}):", ", ".join(rewrite(act, tid, src)) or "no change")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
