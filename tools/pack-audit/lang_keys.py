#!/usr/bin/env python3
"""Audit: no lang file of ours names a key twice (#536).

A JSON object may repeat a key and still parse; the game keeps the last value, so the first text silently vanishes
(the alchemy-salt recipe page once showed the salt pan's text this way). This check reads every lang JSON under mods/,
datapacks/ and resourcepacks/ with the duplicates kept and fails on any repeat.

Run: python3 tools/pack-audit/lang_keys.py   (exit 1 lists file, key and line of each repeat)
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
TREES = ("mods", "datapacks", "resourcepacks")


def duplicates(text):
    """The keys an object in this JSON text repeats, in order of their second appearance."""
    repeats = []

    def pairs(items):
        seen = set()
        for key, _ in items:
            if key in seen:
                repeats.append(key)
            seen.add(key)
        return dict(items)

    json.loads(text, object_pairs_hook=pairs)
    return repeats


def line_of(text, key, nth):
    """The line of the nth (1-based) occurrence of "key": in the text, or 0."""
    needle, at = json.dumps(key) + ":", -1
    for _ in range(nth):
        at = text.find(needle, at + 1)
        if at < 0:
            return 0
    return text.count("\n", 0, at) + 1


def lang_files(root=ROOT):
    for tree in TREES:
        for path in (root / tree).glob("**/lang/*.json"):
            parts = path.relative_to(root).parts
            if ".claude" in parts or "build" in parts or "run" in parts:
                continue
            yield path


def scan(root=ROOT):
    problems = []
    for path in sorted(lang_files(root)):
        text = path.read_text(encoding="utf-8")
        try:
            repeats = duplicates(text)
        except json.JSONDecodeError as e:
            problems.append(f"{path.relative_to(root)}: does not parse: {e}")
            continue
        counts = {}
        for key in repeats:
            counts[key] = counts.get(key, 1) + 1
            problems.append(f"{path.relative_to(root)}:{line_of(text, key, counts[key])}: duplicate key {key}")
    return problems


if __name__ == "__main__":
    found = scan()
    if found:
        print("\n".join(found))
        sys.exit(1)
    print(f"OK: no duplicate keys in {sum(1 for _ in lang_files())} lang files")
