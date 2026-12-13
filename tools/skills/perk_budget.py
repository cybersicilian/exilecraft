#!/usr/bin/env python3
"""The perks, feats and stat increases a character takes by level 999, against the picks it gets (#1824).

Ian, 2 Dec 2026: at 999 a player has been able to take every perk from every skill, and up to 240 stat increases.
Each level past the first deals one offer of two picks: 998 x 2 = 1,996. What perks and feats do not take goes to stats.

    python3 tools/skills/perk_budget.py            # the sum, and the perks still owed by superskill
    python3 tools/skills/perk_budget.py --check    # exits 1 if the sum slips: stats left over above NOW, or feats under FEATS
    python3 tools/skills/perk_budget.py --strict   # exits 1 until the stats left over are STATS +- SLACK (the aim)

The aim (STATS, Ian) is not met yet: the pool is short (tools/skills/check_pool.py; the plan is in
docs/master-list/systems/character.md section 4), so --check holds the figures as they stand today (NOW, 2026-12-06,
#2252). Lower NOW whenever perks land; the check fails if it is ever beaten the wrong way (perks removed).

State on 2026-12-13 (#3461), for Ian to call, not settled here: the sum is 7 under nought (the pool, 2,003, passed the
1,996 picks), so --strict cannot pass. The rules moved under this tool: the 240 cap went on 2026-12-04, and since
2026-12-09 a level gives one card and no stat raise (Draft.STATS = 0, PICKS = 1, #3107), so a character has 998
picks by 999 and no stat raises to count; "Keep them all" (2026-12-11, #2232) sends the pool past twice 999
(check_pool.py). The "owed" list below is the older every-odd-job-to-ten plan, which the written feats replaced.
"""

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"
LEVELS, PICKS, STATS, SLACK = 999, 2, 240, 10
NOW = -7  # stat increases left over on 2026-12-13: 1,996 picks - 1,617 perks - 386 feats and knacks (#2223, #2232)
# Every odd job and superskill holds two branches of five; the feats owed close the sum.
EACH, FEATS = 10, 33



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
        low = [s for g in o["groups"] for s in g["skills"] if s in count and skills[s].get("area") == "odd" and count[s] < EACH]
        mine = max(0, EACH - count[k]) + sum(EACH - count[s] for s in low)
        owed += mine
        print(f"  {k}: {mine} owed (itself and {len(low)} odd jobs to {EACH})")
    more = max(0, FEATS - feats)
    owed += more
    print(f"  feats: {more} owed (to {FEATS})")
    print(f"{owed} perks and feats owed by that rule would leave {stats - owed} stat increases")
    if "--strict" in sys.argv and abs(stats - STATS) > SLACK:
        return f"the sum does not close: {stats} stat increases, aim {STATS} +- {SLACK}"
    if "--check" in sys.argv:
        if stats > NOW:
            return f"perks or feats were lost: {stats} stat increases left over, {NOW} at last count (aim {STATS})"
        if feats < FEATS:
            return f"{feats} feats, fewer than the {FEATS} the sum counts on"
        if stats < NOW:
            print(f"note: {NOW - stats} more perks or feats than last count; lower NOW to {stats}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
