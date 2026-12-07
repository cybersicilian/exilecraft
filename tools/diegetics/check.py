#!/usr/bin/env python3
"""Checks the diegetics kits: every id a kit gives or places is known to the pack and not cut, merged or hidden.

Uses the progression ledger through tools/advancements/ids.py. Creative test sources (ALLOWED) may be hidden. Run from
anywhere; exits non-zero on a problem.
"""
import glob
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.join(ROOT, "tools", "advancements"))
from ids import Ids  # noqa: E402

KITS = os.path.join(ROOT, "tools", "diegetics", "pack", "data", "diegetics", "function")
BAD = {"cut", "merge", "hide"}
ALLOWED = {"manifold:producer", "createaddition:creative_energy"}  # creative test sources
ID = re.compile(r"(?:give @s|setblock \S+ \S+ \S+|fill(?: \S+){6}) ([a-z0-9_]+:[a-z0-9_/]+)")


def main():
    known, problems = Ids.load(), []
    for path in sorted(glob.glob(os.path.join(KITS, "*.mcfunction"))):
        for n, line in enumerate(open(path), 1):
            for ident in ID.findall(line):
                row = known.look("item", ident)
                where = f"{os.path.basename(path)}:{n}"
                if row is None:
                    problems.append(f"{where}: unknown {ident}")
                elif row.change in BAD and ident not in ALLOWED:
                    problems.append(f"{where}: {ident} is {row.change} ({row.where})")
    print("\n".join(problems) or "diegetics kits: all ids known and kept")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
