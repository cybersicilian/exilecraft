#!/usr/bin/env python3
"""The perks, feats and stat increases a character takes by level 999, against the picks it gets (#1824).

Ian, 2 Dec 2026: at 999 a player has been able to take every perk from every skill, and about 400 stat increases.
Each level past the first deals one offer of two picks: 998 x 2 = 1,996. What perks and feats do not take goes to stats.

    python3 tools/skills/perk_budget.py            # the sum, and the perks still owed by superskill
    python3 tools/skills/perk_budget.py --check    # exits 1 when the stats left over are not STATS +- SLACK
"""

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"
LEVELS, PICKS, STATS, SLACK = 999, 2, 400, 25
# Perks a skill of each kind should hold: an odd job has two branches of five, a superskill three of three.
ODD, SUPER = 10, 9


def main():
    skills = {}
    for f in sorted(DATA.glob("skills/*.json")):
        o = json.loads(f.read_text(encoding="utf-8"))
        skills[o["skill"]] = o
    count = {k: sum(len(b["nodes"]) for b in o["branches"]) for k, o in skills.items()}
    feats = sum(len(json.loads(f.read_text(encoding="utf-8"))["feats"]) for f in DATA.glob("feats/*.json"))
    picks, perks = (LEVELS - 1) * PICKS, sum(count.values())
    stats = picks - perks - feats
    print(f"{picks} picks by level {LEVELS}: {perks} perks, {feats} feats, {stats} stat increases (aim {STATS} +- {SLACK})")
    owed = 0
    for k, o in skills.items():
        if not o.get("groups"):
            continue
        mine = max(0, SUPER - count[k])
        low = [s for g in o["groups"] for s in g["skills"] if s in count and skills[s].get("area") == "odd" and count[s] < ODD]
        mine += sum(ODD - count[s] for s in low)
        owed += mine
        print(f"  {k}: {mine} owed (superskill to {SUPER}, {len(low)} odd jobs to {ODD})")
    print(f"{owed} perks owed by that rule would leave {stats - owed} stat increases")
    if "--check" in sys.argv and abs(stats - STATS) > SLACK:
        return f"the sum does not close: {stats} stat increases, aim {STATS}"
    return 0


if __name__ == "__main__":
    sys.exit(main())
