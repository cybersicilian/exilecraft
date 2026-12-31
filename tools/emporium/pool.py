#!/usr/bin/env python3
"""Writes Rhev Boul's stock pool: every obtainable item and block in the progression ledger, with its act.

The Emporium (docs/emporium.md) draws its junk from this pool: rows whose change keeps them in the game (keep, recipe,
gate, hook, loot, retag, worldgen), with a numeric act, and a plain item id. Cut, hidden and merged rows, mechanics,
wildcards and the pack's coins stay out, and so do the Emporium's own curios (sold at their own price).

    python3 tools/emporium/pool.py          # writes the pool
    python3 tools/emporium/pool.py --check  # fails when the written pool is stale
"""
import csv
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
LEDGER = os.path.join(ROOT, "docs", "progression", "ledger", "*.csv")
OUT = os.path.join(ROOT, "mods", "exile-legends", "src", "main", "resources", "data", "exile_legends", "exile",
                   "emporium", "pool.json")
KEPT = {"keep", "recipe", "gate", "hook", "loot", "retag", "worldgen"}
KINDS = {"item", "block"}
ID = re.compile(r"^[a-z0-9_.-]+:[a-z0-9_./-]+$")
LEFT_OUT = re.compile(r"(_spawn_egg$|^exile_commons:.*coin|^exile_legends:(lawn_flamingo|disco_ball|kazoo)$"
                      r"|^exile_core:(wire_bundle|signal_bundle|actuated_block)$"
                      r"|command_block|structure_block|^minecraft:(barrier|light|jigsaw|debug_stick|knowledge_book)$)")


def pool():
    acts = {}
    for path in sorted(glob.glob(LEDGER)):
        with open(path, newline="") as f:
            for row in csv.DictReader(f):
                item, act = (row.get("item") or "").strip(), (row.get("act") or "").strip()
                if row.get("change") not in KEPT or row.get("kind") not in KINDS or not act.isdigit():
                    continue
                if not ID.match(item) or item.startswith("mechanic:") or LEFT_OUT.search(item):
                    continue
                acts[item] = min(int(act), acts.get(item, 99))
    return dict(sorted(acts.items()))


def main():
    text = json.dumps(pool(), indent=1) + "\n"
    if "--check" in sys.argv:
        with open(OUT) as f:
            if f.read() != text:
                sys.exit("tools/emporium/pool.py: the Emporium's pool is stale; run it")
        return
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w") as f:
        f.write(text)
    print(f"{len(json.loads(text))} oddments in the pool -> {os.path.relpath(OUT, ROOT)}")


if __name__ == "__main__":
    main()
