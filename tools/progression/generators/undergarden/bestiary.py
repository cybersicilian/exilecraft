#!/usr/bin/env python3
"""Bestiary pages for The Undergarden's mobs (#331).

    python3 tools/progression/generators/undergarden/bestiary.py           write the pages and lang lines
    python3 tools/progression/generators/undergarden/bestiary.py --check   report staleness, write nothing

Rows: bestiary.json next to this file (kind, habitat, lore, behaviour, weaknesses, resistances). The act of each mob is
its `mob:` row in docs/progression/ledger/undergarden.csv (gen_undergarden.py writes it), so the two never disagree.
Every mob with a loot table in the jar lists its drops; the Minion has none.
"""
import csv, json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.abspath(os.path.join(HERE, "../..")))
from bestiary_pages import ROOT, Species, Table, cli  # noqa: E402

NS = "undergarden"
TABLE = os.path.join(HERE, "bestiary.json")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/undergarden.csv")
NO_LOOT = {"undergarden:minion"}


def acts() -> dict[str, int]:
    with open(LEDGER, newline="", encoding="utf-8") as f:
        return {r["item"][4:]: int(r["act"]) for r in csv.DictReader(f) if r["item"].startswith("mob:")}


def table() -> Table:
    with open(TABLE, encoding="utf-8") as f:
        rows = {k: v for k, v in json.load(f).items() if not k.startswith("_")}
    act = acts()
    missing = sorted(set(act) - {f"{NS}:{m}" for m in rows}) + sorted(f"{NS}:{m}" for m in rows if f"{NS}:{m}" not in act)
    if missing:
        sys.exit("undergarden bestiary: ledger and table disagree on " + ", ".join(missing))
    species = [Species(f"{NS}:{m}", r["kind"], act[f"{NS}:{m}"], tuple(r["habitat"]), r["lore"], r["behaviour"],
                       tuple(r.get("weaknesses", [])), tuple(r.get("resistances", []))) for m, r in rows.items()]
    return Table(species, lambda e: e not in NO_LOOT, frozenset({NS}), "undergarden bestiary")


if __name__ == "__main__":
    cli(table)
