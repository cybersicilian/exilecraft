"""Puts each skill's importance rank and foundation (tools/skills/importance.json) into its file, right after "area".

Ian, 2026-12-03: skills rank 1 (most) to 5 (least) by how much they weigh on the character level
(docs/progression/skill-importance.md). Bonus skills ("character_level": false) take none.
"""

import json
from pathlib import Path

TABLE = json.loads((Path(__file__).resolve().parent / "importance.json").read_text(encoding="utf-8"))
RANKS = TABLE["ranks"]
# The skill each founded skill is built on (Foundation.java): learns faster behind it, braked far ahead.
FOUNDATIONS = TABLE.get("foundations", {})


def ranked(d):
    """A copy of the skill file with "importance" (and any "foundation") after "area"; fails on a levelled skill with no rank."""
    skill = d["skill"]
    if d.get("character_level", True) is False:
        return {k: v for k, v in d.items() if k not in ("importance", "foundation")}
    if skill not in RANKS:
        raise SystemExit(f"{skill}: no rank in tools/skills/importance.json")
    out = {}
    for k, v in d.items():
        if k in ("importance", "foundation"):
            continue
        out[k] = v
        if k == "area":
            out["importance"] = RANKS[skill]
            if skill in FOUNDATIONS:
                out["foundation"] = FOUNDATIONS[skill]
    return out
