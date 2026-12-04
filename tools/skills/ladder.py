#!/usr/bin/env python3
"""The perk ladder (Ian, 2026-12-04): a branch holds seven perks, at skill levels 5, 10, 15, 25, 40, 65 and 90.

New perks live in ladder_perks.json, one list per branch in its seven-step order: an existing node's id, or a new
node {"id", "name", "text"}; that list may reorder a branch's old perks too. Branches still written with five perks or fewer (the old 15/30/50/70/90 tables) sit at 5, 25, 40, 65 and 90 until
their two new perks are written; a branch of six or seven sits on the full ladder. A node's level comes from its place
in the branch, never from the number written in a design table, so the generators (gen_skills_30.py,
gen_skills_niche.py) and the skill files all read it from here.

    python3 tools/skills/ladder.py            # re-levels every branch in the skill files
    python3 tools/skills/ladder.py --check    # fails if a branch is off its ladder; says how many hold seven
"""
import json
import sys
from pathlib import Path

LADDER = (5, 10, 15, 25, 40, 65, 90)
FIVE = (5, 25, 40, 65, 90)
# A superskill's mastery branch of three (once 15, 50, 90) keeps its capstone at 90 until it holds seven too (Ian: "Yes, seven too").
SUPER_THREE = (15, 40, 90)
SKILLS = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/data/exile_core/exile/skills"
ADDED = Path(__file__).resolve().parent / "ladder_perks.json"
_added = None


def added():
    """The branches ladder_perks.json lays out: {skill: {branch id: [node id or new node, ...]}}."""
    global _added
    if _added is None:
        _added = {k: v for k, v in json.loads(ADDED.read_text(encoding="utf-8")).items() if not k.startswith("_")}
    return _added


def write_added(data):
    """Writes ladder_perks.json in its house layout: a new node to a line, a branch's old ids together on one line."""
    def row(items):
        lines, ids = [], []
        for n in items:
            if isinstance(n, str):
                ids.append(json.dumps(n))
                continue
            if ids:
                lines.append(", ".join(ids))
                ids = []
            lines.append(json.dumps(n, ensure_ascii=False))
        if ids:
            lines.append(", ".join(ids))
        return ",\n".join("      " + line for line in lines)

    out = []
    for key, value in data.items():
        if key.startswith("_"):
            out.append(f"  {json.dumps(key)}: {json.dumps(value, ensure_ascii=False)}")
            continue
        branches = ",\n".join(f"    {json.dumps(b)}: [\n{row(items)}\n    ]" for b, items in value.items())
        out.append(f"  {json.dumps(key)}: {{\n{branches}\n  }}")
    ADDED.write_text("{\n" + ",\n".join(out) + "\n}\n", encoding="utf-8")


def lay_out(skill_id, branch):
    """Puts a branch's nodes in ladder_perks.json's order, new nodes included; a branch it doesn't name is left as it is."""
    order = added().get(skill_id, {}).get(branch["id"])
    if order is None:
        return
    have = {n["id"]: n for n in branch["nodes"]}
    nodes, named = [], set()
    for e in order:
        if isinstance(e, str):
            if e not in have:
                raise SystemExit(f"ladder_perks.json: {skill_id}.{branch['id']} has no node {e}")
            nodes.append(have[e])
            named.add(e)
        else:
            nodes.append({**have.get(e["id"], {}), "id": e["id"], "name": e["name"], "text": e["text"]})
            named.add(e["id"])
    left = set(have) - named
    if left:
        raise SystemExit(f"ladder_perks.json: {skill_id}.{branch['id']} leaves out {sorted(left)}")
    branch["nodes"] = nodes


def levels_for(n, superskill=False):
    """The levels of a branch of n nodes, first to last."""
    if superskill and n == len(SUPER_THREE):
        return list(SUPER_THREE)
    if not 1 <= n <= len(LADDER):
        raise ValueError(f"a branch holds one to {len(LADDER)} nodes, not {n}")
    return list((FIVE if n <= len(FIVE) else LADDER)[:n])


def relevel(skill):
    """Lays out a skill table's branches (ladder_perks.json) and sets every node's level by its place; returns the skill."""
    for b in skill.get("branches", []):
        lay_out(skill["skill"], b)
        for node, level in zip(b["nodes"], levels_for(len(b["nodes"]), skill.get("area") == "super")):
            node["level"] = level
    return skill


def main():
    check = "--check" in sys.argv
    off, full, total = [], 0, 0
    for f in sorted(SKILLS.glob("*.json")):
        d = json.loads(f.read_text(encoding="utf-8"))
        before = [[n["level"] for n in b["nodes"]] for b in d.get("branches", [])]
        relevel(d)
        moved = False
        for b, was in zip(d.get("branches", []), before):
            total += 1
            full += len(b["nodes"]) == len(LADDER)
            if was != [n["level"] for n in b["nodes"]]:
                off.append(f"{d['skill']}.{b['id']}")
                moved = True
        if moved and not check:
            f.write_text(json.dumps(d, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{full} of {total} branches hold seven perks; {len(off)} {'off the ladder' if check else 're-levelled'}")
    if check and off:
        raise SystemExit("off the ladder: " + ", ".join(off[:20]))


if __name__ == "__main__":
    main()
