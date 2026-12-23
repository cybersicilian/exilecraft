#!/usr/bin/env python3
"""Perks and feats outpace twice the character level (Ian, 2026-12-04).

Each level keeps one stat raise and then another stat raise or one perk or feat (libs/exile-rules Draft), so a player
who always takes the perk or feat needs one a level. Ian's rule: "the number of feats and perks should ALWAYS outpace
twice the player's level so they can always make that choice if they want", counted over the whole game (his card:
"Count the whole game"), so every perk, feat and knack in the data must outnumber 2 x 999.

    python3 tools/skills/check_pool.py            # reports the count and any shortfall
    python3 tools/skills/check_pool.py --strict   # fails while there is a shortfall
"""
import json
import sys
from pathlib import Path

MAX_LEVEL = 999  # CharacterLevel.MAX_LEVEL
DATA = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/data/exile_core/exile"


def feats_in(path):
    data = json.loads(path.read_text(encoding="utf-8"))
    items = data if isinstance(data, list) else data.get("feats", data)
    if isinstance(items, dict):
        items = list(items.values())
    return [f for f in items if isinstance(f, dict) and "id" in f]


def active_feats(data):
    """SkillTable.FeatList loads every non-deferred feat, including level-up-only knacks."""
    for path in sorted((data / "feats").rglob("*.json")):
        for feat in feats_in(path):
            if "deferred" not in feat:
                yield feat


def count():
    """(perks, feats, knacks) in the data."""
    perks = sum(len(b.get("nodes", [])) for f in sorted((DATA / "skills").glob("*.json"))
                for b in json.loads(f.read_text(encoding="utf-8")).get("branches", []))
    feats = [f for p in sorted((DATA / "feats").glob("*.json")) for f in feats_in(p)]
    knacks = sum(1 for f in feats if f.get("knack"))
    return perks, len(feats) - knacks, knacks


def main():
    perks, feats, knacks = count()
    total, need = perks + feats + knacks, 2 * MAX_LEVEL + 1
    print(f"{perks} perks + {feats} feats + {knacks} knacks = {total}; twice level {MAX_LEVEL} needs {need}")
    if total < need:
        print(f"SHORT by {need - total}: write more perks or feats (#2232)")
        if "--strict" in sys.argv:
            sys.exit(1)


if __name__ == "__main__":
    main()
