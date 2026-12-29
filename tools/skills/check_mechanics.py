#!/usr/bin/env python3
"""Validate the perk and feat review against the loaded catalog. This checks review coverage only.

Run python3 tools/skills/check_mechanics.py --open [--prefix feat.] for the remaining questions.
The first pass compared each description with production source excerpts and followed shared
helpers in a second pass. A reference is a starting point for a trace, never gameplay proof.
'consistent' means no mismatch identified in that screen. 'trace' means insufficient evidence.
'candidate' is an unconfirmed mismatch, including possible intentional bounds or false positives.
'changed' records a reviewed code correction. 'partial' records a remaining limit after a change.
Changed rows still require play tests. For reproduction use git history of the listed files.
"""
import argparse
import csv
import json
from collections import Counter
from pathlib import Path

from check_pool import DATA, active_feats

REVIEW = Path(__file__).with_name("mechanics_review.tsv")
OPEN = {"candidate", "partial", "trace"}
STATES = OPEN | {"consistent", "changed"}


def catalog():
    for path in sorted((DATA / "skills").glob("*.json")):
        table = json.loads(path.read_text(encoding="utf-8"))
        for branch in table.get("branches", []):
            for node in branch["nodes"]:
                yield table["skill"] + "." + node["id"], node["text"]
    for node in active_feats(DATA):
        if not node.get("knack"):
            yield "feat." + node["id"], node["text"]


def validate(rows, entries, root):
    expected = {}
    for key, text in entries:
        if key in expected:
            raise ValueError(f"Repeated catalog ID {key}")
        expected[key] = text
    references = set()
    for row in rows:
        key = row["id"]
        if key not in expected:
            raise ValueError(f"Duplicate or obsolete review for {key}")
        if row["description"] != expected.pop(key):
            raise ValueError(f"Review the changed description for {key}")
        if row["status"] not in STATES or not row["note"].strip():
            raise ValueError(f"Invalid review for {key}")
        references.update(row["sources"].split("|"))
    if expected:
        raise ValueError(f"Missing reviews for {', '.join(expected)}")
    for path in sorted(references):
        if not path.startswith(("mods/", "libs/")) or not (root / path).is_file():
            raise ValueError(f"Missing source {path}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--open", action="store_true", help="Show unresolved rows")
    parser.add_argument("--prefix", default="", help="Filter displayed IDs")
    parser.add_argument("--strict", action="store_true", help="Fail if any selected rows are unresolved")
    args = parser.parse_args()
    with REVIEW.open(encoding="utf-8", newline="") as file:
        rows = list(csv.DictReader(file, delimiter="\t"))
    validate(rows, catalog(), Path(__file__).resolve().parents[2])
    selected = [r for r in rows if r["id"].startswith(args.prefix)]
    if not selected:
        parser.error("No matching IDs")
    for feat in (False, True):
        counts = Counter(r["status"] for r in selected if r["id"].startswith("feat.") == feat)
        if counts:
            print(sum(counts.values()), "feats" if feat else "perks", dict(sorted(counts.items())))
    pending = [r for r in selected if r["status"] in OPEN]
    if args.open:
        for row in pending:
            print(row["id"], row["status"], row["description"], row["note"], row["sources"], sep="\t")
    print(len(pending), "open reviews out of", len(selected))
    if pending and args.strict:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
