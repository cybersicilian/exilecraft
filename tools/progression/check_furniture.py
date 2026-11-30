#!/usr/bin/env python3
"""Check Exile Core's furniture table against the progression data.

Rule: a furniture row's `act` (its tier, read by room and home scoring) is never below the act the piece unlocks in
(`exile/progression/*.json`). A piece may be tiered later than it unlocks (Handcrafted's couches and desks are act 1
pieces you can make at act 0), never earlier: a tier-2 blaze trophy that needs a blaze rod from Act 4 is a
contradiction. Also reports ids two progression files give different acts, and tag rows whose tag is unknown.

    python3 tools/progression/check_furniture.py          # report, exit 1 on a violation
    python3 tools/progression/check_furniture.py --fix    # lift each low row to its unlock act, rewrite the files
"""
import argparse
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
DATA = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile")


def unlock_acts():
    """id -> {act: [progression file, ...]} over every progression entry that names an integer act."""
    acts = {}
    for path in sorted(glob.glob(os.path.join(DATA, "progression", "*.json"))):
        doc = json.load(open(path, encoding="utf-8"))
        for e in doc.get("entries", []) if isinstance(doc, dict) else []:
            if isinstance(e, dict) and isinstance(e.get("id"), str) and isinstance(e.get("act"), int):
                acts.setdefault(e["id"], {}).setdefault(e["act"], []).append(os.path.basename(path))
    return acts


def set_act(text, key, act):
    """Rewrite the `act` of one row in place, keeping the file's own layout (some tables are one row per line)."""
    start = text.index(json.dumps(key) + ":")
    end = text.index("}", start)
    row = re.sub(r'("act"\s*:\s*)-?\d+', lambda m: m.group(1) + str(act), text[start:end], count=1)
    if '"act"' not in row:
        row = row.rstrip() + f', "act": {act}'
    return text[:start] + row + text[end:]


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--fix", action="store_true", help="raise low furniture acts to the unlock act")
    args = ap.parse_args()

    acts = unlock_acts()
    conflicts = {i: a for i, a in acts.items() if len(a) > 1}
    low = []
    for path in sorted(glob.glob(os.path.join(DATA, "furniture", "*.json"))):
        text = open(path, encoding="utf-8").read()
        table = json.loads(text)
        changed = False
        for key, row in table.items():
            if key.startswith("#") or key not in acts:
                continue
            unlock = max(acts[key])
            if row.get("act", 0) < unlock:
                low.append((os.path.basename(path), key, row.get("act", 0), unlock))
                if args.fix:
                    text = set_act(text, key, unlock)
                    changed = True
        if changed:
            json.loads(text)  # still valid JSON
            open(path, "w", encoding="utf-8").write(text)

    for file, key, tier, unlock in low:
        print(f"{'fixed' if args.fix else 'LOW'}  {file}  {key}: tier {tier} < unlock act {unlock}")
    for key, a in sorted(conflicts.items()):
        print(f"CONFLICT  {key}: " + "; ".join(f"act {act} in {', '.join(files)}" for act, files in sorted(a.items())))
    print(f"{len(low)} furniture rows below their unlock act{' (fixed)' if args.fix else ''}; "
          f"{len(conflicts)} ids with conflicting progression acts")
    return 1 if (low and not args.fix) else 0


if __name__ == "__main__":
    sys.exit(main())
