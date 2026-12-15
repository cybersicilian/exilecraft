#!/usr/bin/env python3
"""Checks the ids the progression tabs name (tools/advancements/tabs/*.json; guide: docs/progression/advancements.md).

Every item, mob and dimension a criterion names, every icon and every `give` must be known (a progression-ledger row,
or one of our mods' lang names it) and not cut or merged; an icon must be an item, not one of our blocks with no item; every note must be a hint some mod defines. A criterion
whose every alternative belongs to a later act than its tab is printed as a warning. Tags, biomes, skills and
advancements are not checked (gen.py --check checks the tabs' own structure). Run from anywhere; exits non-zero on a
problem.
"""
import glob
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from ids import Ids  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TABS = os.path.join(ROOT, "tools", "advancements", "tabs")
# What kind of id a criterion's match names; hint criteria only for the triggers whose subject is an item or block.
ID_KIND = {"have": "item", "kill": "mob", "dimension": "dimension"}
ITEM_TRIGGERS = {"pickup", "place", "craft", "eat"}


def ns(default, ident):
    return ident if ":" in ident else f"{default}:{ident}"


def check_match(where, kind, match, act, known, problems, warnings):
    """Each alternative must be a known, uncut id; the criterion is early for its tab only if every one is later."""
    later = []
    alts = [i.strip() for i in (match or "").split("|") if i.strip() and not i.strip().startswith("#")]
    for ident in alts:
        if "*" in ident:
            if not known.any_match(kind, ident):
                problems.append(f"{where}: no known {kind} fits {ident}")
            continue
        row = known.look(kind, ident)
        if row is None:
            problems.append(f"{where}: unknown {kind} {ident}")
        elif row.change in ("cut", "merge"):
            problems.append(f"{where}: {ident} is {row.change} ({row.where})")
        elif act is not None and row.act is not None and row.act > act:
            later.append(f"{ident} is Act {row.act} ({row.where})")
    if later and len(later) == len(alts):
        warnings.append(f"{where}: {'; '.join(later)}, tab is Act {act}")


def check_icon(where, icon, known, problems, warnings, exists=()):
    check_match(where, "item", icon, None, known, problems, warnings)
    if icon and known.block_only(icon):
        problems.append(f"{where}: {icon} is a block with no item; NeoForge would load the node with no display, "
                        "hidden from the tree and the Wayfinder")
    elif icon and known.no_item(icon):
        problems.append(f"{where}: {icon} is ours and has no item model (a formed machine's id is not an item); "
                        "NeoForge would load the node with no display")
    elif icon and known.tree_seed(icon) and icon not in exists:
        problems.append(f"{where}: {icon} is a Dynamic Trees seed; give the node `exists` on it, or it loads with no "
                        "display where Dynamic Trees is missing")


def check_criteria(where, criteria, act, known, problems, warnings):
    for c in criteria:
        kind = ID_KIND.get(c.get("kind")) or ("item" if c.get("kind") == "hint" and c.get("trigger") in ITEM_TRIGGERS
                                             else None)
        if kind:
            check_match(where, kind, c.get("match"), act, known, problems, warnings)


def main():
    known = Ids.load()
    hints = set()
    for p in glob.glob(f"{ROOT}/mods/*/src/main/resources/data/*/exile/hints/*.json"):
        n = p.split("/data/")[1].split("/")[0]
        hints.update(ns(n, k) for k in json.load(open(p, encoding="utf-8")) if not k.startswith("_"))
    problems, warnings, nodes = [], [], 0
    tabs = sorted(glob.glob(os.path.join(TABS, "*.json")))
    for p in tabs:
        t = json.load(open(p, encoding="utf-8"))
        tab, act = f"{t['mod']}:{t['tab']}", t.get("act")
        check_icon(f"{tab}/root icon", t.get("icon"), known, problems, warnings)
        check_criteria(f"{tab}/root", t.get("opens", []), act, known, problems, warnings)
        for nid, n in t.get("nodes", {}).items():
            nodes += 1
            where = f"{tab}/{nid}"
            check_icon(f"{where} icon", n.get("icon"), known, problems, warnings, n.get("exists", ()))
            for g in n.get("give", []):
                check_match(f"{where} give", "item", g.split("*")[0].strip(), None, known, problems, warnings)
            check_criteria(where, n.get("criteria", []), act, known, problems, warnings)
            for h in n.get("notes", []):
                if ns(t["mod"], h) not in hints:
                    problems.append(f"{where}: writes unknown note {ns(t['mod'], h)}")
    for w in warnings:
        print("warning:", w)
    for p in problems:
        print(p)
    print(f"{nodes} nodes in {len(tabs)} tabs, {len(problems)} problems, {len(warnings)} act warnings")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
