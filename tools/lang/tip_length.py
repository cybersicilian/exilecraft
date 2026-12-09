#!/usr/bin/env python3
"""Keeps tooltip lines short (#1807; docs/feedback.md § A card at rest has no sentences).

A line a card or hover shows (a modifier's or item's description, a tooltip line, a bestiary behaviour) is at most
LIMIT characters in every pack mod's en_us.json. Lines already longer when the check came in are listed in
tip_length_known.json and shrink off it as they are shortened; a new or lengthened one fails.

    python3 tools/lang/tip_length.py           # check
    python3 tools/lang/tip_length.py --known   # rewrite the known list from what is long today (only to shrink it)
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
KNOWN = os.path.join(os.path.dirname(os.path.abspath(__file__)), "tip_length_known.json")
LIMIT = 150
TIP = re.compile(r"^(modifier|item|block)\..+\.(description|tooltip)(\.\d+)?$|\.tooltip(\.\d+)?$|\.bestiary\..+\.behaviour$")


def long_lines():
    """{key: length} of every tooltip line over LIMIT, across the pack's own mods."""
    out = {}
    for path in sorted(glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/assets/*/lang/en_us.json"))):
        with open(path, encoding="utf-8") as f:
            lang = json.load(f)
        for k, v in lang.items():
            if isinstance(v, str) and TIP.search(k) and len(v) > LIMIT:
                out[k] = len(v)
    return out


def main():
    found = long_lines()
    if "--known" in sys.argv:
        with open(KNOWN, encoding="utf-8") as f:
            known = set(json.load(f))
        kept = sorted(k for k in found if k in known)   # never adds: a new long line is fixed, not listed
        with open(KNOWN, "w", encoding="utf-8") as f:
            json.dump(kept, f, indent=2)
            f.write("\n")
        print(f"known long tips: {len(kept)}")
        return 0
    with open(KNOWN, encoding="utf-8") as f:
        known = set(json.load(f))
    new = {k: n for k, n in found.items() if k not in known}
    for k, n in sorted(new.items()):
        print(f"{k}: {n} characters, over {LIMIT}")
    print(f"tooltip lines over {LIMIT}: {len(found)} ({len(found) - len(new)} known, {len(new)} new)")
    return 1 if new else 0


if __name__ == "__main__":
    sys.exit(main())
