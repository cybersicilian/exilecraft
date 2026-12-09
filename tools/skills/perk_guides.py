#!/usr/bin/env python3
"""Lays tools/skills/perk_guides.json over the skill tables in place: each perk node's "needs" (what to hold, wear or
stand at; "" for nothing) and "how" (how to use it), which its tooltip shows (PerkGuide), and any "effects" rows the passive engine reads at a flat
"value" while the node is held (docs/progression/passives.md, "Perk effects"). The skill generators lay the
same file over what they write (player_text.apply), so a regenerated table keeps its guides.

    python3 tools/skills/perk_guides.py            # write the guides into exile/skills/*.json
    python3 tools/skills/perk_guides.py --merge a.json [b.json ...]   # add drafted guides to perk_guides.json first

Then `python3 tools/skills/check_perks.py --write` refreshes the tally and the live list.
"""
import argparse
import json
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
SKILLS = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/skills"
GUIDES = HERE / "perk_guides.json"
# Player text: no design notes (docs/feedback.md § Plain words), and never a mod's name.
NOT_FOR_PLAYERS = re.compile(r"#\d|\bActs? \d|\.json|vanilla|`|_|\b(Create|Tide|ParCool|Tinkers|Mekanism|Oritech|"
                             r"Ars|Iron's|Farmer's Delight|Supplementaries|MineTorio|Curios|JEI|Jade)\b")


def nodes():
    for f in sorted(SKILLS.glob("*.json")):
        table = json.loads(f.read_text(encoding="utf-8"))
        yield f, table, [(f"{table['skill']}.{n['id']}", n) for b in table.get("branches", []) for n in b["nodes"]]


def merge(paths: list[Path]) -> int:
    guides = json.loads(GUIDES.read_text(encoding="utf-8")) if GUIDES.exists() else {}
    known = {nid for _, _, ns in nodes() for nid, _ in ns}
    bad = 0
    for p in paths:
        for nid, g in json.loads(p.read_text(encoding="utf-8")).items():
            if nid not in known:
                print(f"{p.name}: {nid} is no perk node", file=sys.stderr)
                bad += 1
                continue
            needs, how = g.get("needs", ""), g.get("how", "").strip()
            if not how or NOT_FOR_PLAYERS.search(needs + " " + how):
                print(f"{p.name}: {nid}: empty or not player text: {g}", file=sys.stderr)
                bad += 1
                continue
            guides[nid] = {"needs": needs.strip(), "how": how}
            if g.get("effects"):
                guides[nid]["effects"] = g["effects"]
    GUIDES.write_text(json.dumps(dict(sorted(guides.items())), indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{len(guides)} guides in {GUIDES.relative_to(ROOT)}")
    return 1 if bad else 0


def lay() -> int:
    guides = json.loads(GUIDES.read_text(encoding="utf-8"))
    laid = 0
    for f, table, ns in nodes():
        changed = False
        for nid, n in ns:
            g = guides.get(nid)
            if g and (n.get("needs"), n.get("how"), n.get("effects")) != (g["needs"], g["how"], g.get("effects")):
                n["needs"], n["how"] = g["needs"], g["how"]
                if "effects" in g:
                    n["effects"] = g["effects"]
                changed = True
                laid += 1
        if changed:
            f.write_text(json.dumps(table, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{laid} perk nodes given their guide")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--merge", nargs="+", type=Path)
    a = ap.parse_args()
    if a.merge and merge(a.merge):
        return 1
    return lay()


if __name__ == "__main__":
    sys.exit(main())
