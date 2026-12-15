#!/usr/bin/env python3
"""The perks and feats in the pool against the picks a character gets by level 999 (#1824, #3461).

A level past the first deals one card and no stat raise (Draft.PICKS = 1, STATS = 0; Ian, 2026-12-09, #3107), so a
character takes 998 by level 999. The pool rule stands alone (tools/skills/check_pool.py: perks + feats + knacks
exceed twice 999, so no two characters need draw the same half).

    python3 tools/skills/perk_budget.py            # the count
    python3 tools/skills/perk_budget.py --check    # exits 1 if perks or feats were lost since the last count (NOW)

Retired (Ian, 2026-12-14, #3461): the aim of "up to 240 stat increases" (2 Dec) that this tool closed a sum on, with
its --strict mode and its list of perks "owed" by superskill. The stat raises it counted went on 2026-12-09, and the
pool rule and the aim could not both hold (the aim allowed 1,756 perks and feats, the pool rule needs 1,999).
Raise NOW whenever perks or feats land.
"""

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"
LEVELS, PICKS = 999, 1
NOW = 2003  # the pool on 2026-12-13: 1,617 perks + 386 feats and knacks (#2223, #2232)


def main():
    if "--strict" in sys.argv:
        return "--strict is retired with the 240 aim (Ian, 2026-12-14, #3461); the pool rule is check_pool.py --strict"
    perks = 0
    for f in sorted(DATA.glob("skills/*.json")):
        perks += sum(len(b["nodes"]) for b in json.loads(f.read_text(encoding="utf-8"))["branches"])
    feats = sum(len(json.loads(f.read_text(encoding="utf-8"))["feats"]) for f in DATA.glob("feats/*.json"))
    picks, pool = (LEVELS - 1) * PICKS, perks + feats
    print(f"{picks} picks by level {LEVELS}: a pool of {pool} ({perks} perks, {feats} feats and knacks), "
          f"{pool / picks:.2f} to a pick")
    if "--check" in sys.argv:
        if pool < NOW:
            return f"perks or feats were lost: a pool of {pool}, {NOW} at last count"
        if pool > NOW:
            print(f"note: {pool - NOW} more perks or feats than last count; raise NOW to {pool}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
