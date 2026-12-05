#!/usr/bin/env python3
"""Checks that every perk node in the skill tables either acts in play or says why it does not yet (#98).

A node acts when its full id ("mining.tunneler") appears in mod or library Java (not a comment, not a GameTest) or in
an exile/ data file (perk_uses, for instance), or when it carries "grants". Otherwise exile/perk_status/deferred.json must name it, its branch
("mining/prospector") or its skill ("lich") with the reason and the issue that will carry it out. A deferral on a node
that acts is stale and is reported too.

    python3 tools/skills/check_perks.py            # counts by area; exits 1 on an unexplained or stale node
    python3 tools/skills/check_perks.py --list     # also lists every deferred node with its reason
    python3 tools/skills/check_perks.py --area settle --list
"""

import argparse
import json
import re
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"
DEFERRED = DATA / "perk_status/deferred.json"
ID = re.compile(r'"([a-z0-9_]+\.[a-z0-9_]+)"')
# Javadoc and line comments: an id named only in a comment ("e.g. \"mining.tap_test\"") is no hook.
COMMENT = re.compile(r"/\*.*?\*/|^\s*//.*?$", re.S | re.M)


def referenced():
    """Every quoted "a.b" string in mod and rules-library Java (not GameTests) and in exile/ data outside the skill tables."""
    found = set()
    for p in [*ROOT.glob("mods/*/src/main/java/**/*.java"), *ROOT.glob("libs/*/src/main/java/**/*.java")]:
        if not p.name.endswith("GameTest.java"):
            found.update(ID.findall(COMMENT.sub("", p.read_text(encoding="utf-8", errors="ignore"))))
    for p in ROOT.glob("mods/*/src/main/resources/data/*/exile/**/*.json"):
        if p.parent.name != "skills" and p != DEFERRED:
            found.update(ID.findall(p.read_text(encoding="utf-8", errors="ignore")))
    return found


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--area")
    ap.add_argument("--list", action="store_true")
    args = ap.parse_args()

    deferred = {k: v for k, v in json.loads(DEFERRED.read_text(encoding="utf-8")).items() if not k.startswith("_")}
    used_keys = set()
    refs = referenced()
    acts, waits, wrong = Counter(), Counter(), []
    listing = []
    for f in sorted((DATA / "skills").glob("*.json")):
        table = json.loads(f.read_text(encoding="utf-8"))
        skill, area = table["skill"], table.get("area", "?")
        for branch in table.get("branches", []):
            for node in branch["nodes"]:
                nid = f"{skill}.{node['id']}"
                keys = [k for k in (nid, f"{skill}/{branch['id']}", skill) if k in deferred]
                hooked = nid in refs or bool(node.get("grants"))
                used_keys.update(keys)
                if hooked:
                    acts[area] += 1
                    if nid in deferred:
                        wrong.append(f"{nid}: acts, but deferred.json still defers it")
                elif keys:
                    waits[area] += 1
                    if not args.area or args.area == area:
                        listing.append(f"  {nid} (L{node['level']}): {deferred[keys[0]]}")
                else:
                    wrong.append(f"{nid} ({area}): no hook and no deferral reason")
    for k in sorted(set(deferred) - used_keys):
        wrong.append(f"deferred.json: {k} names no node, branch or skill")

    for area in sorted(set(acts) | set(waits)):
        if not args.area or args.area == area:
            print(f"{area:8} {acts[area]:4} act, {waits[area]:4} deferred")
    print(f"total    {sum(acts.values()):4} act, {sum(waits.values()):4} deferred")
    if args.list:
        print("\n".join(listing))
    if wrong:
        print("\n".join(wrong), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
