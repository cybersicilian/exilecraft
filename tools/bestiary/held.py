#!/usr/bin/env python3
"""Bestiary pages held back until their creatures exist (Ian, 2026-12-13, #3457 and #3485).

A held page is a finished page for a creature nobody has met in the game yet. It lives here, outside the mods'
resources, so it does not ship: tools/bestiary/held/<mod>/<namespace>/<path>.json is the page that belongs at
mods/<mod>/src/main/resources/data/<namespace>/exile/bestiary/<path>.json. Its words stay where they were written
(species.csv, accounts.csv, anatomy.csv, the behaviour lines) and the generators leave them out of what ships:

  gen_systema.py    writes no name for a held creature, and does not ask for its page
  gen_accounts.py   writes no account for it and none of the anatomy notes filed under it alone

Every other tool reads only the pages in the mods, so a held creature is in no census, budget or span.

  python3 tools/bestiary/held.py                      list what is held
  python3 tools/bestiary/held.py hold ENTITY...       move pages here (exile_frontier:anu)
  python3 tools/bestiary/held.py release ENTITY...    move pages back into their mods
  python3 tools/bestiary/held.py --check              exit 1 if a held page is also shipped, is misfiled, or has no
                                                      name in species.csv

After a hold or a release run gen_systema.py and gen_accounts.py, then the census, budgets, spans and master list
(docs/bestiary.md, "Held pages").
"""
import csv
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
DIR = HERE / "held"


def shipped_path(held_file):
    """Where a held page belongs in its mod."""
    mod, ns, *rest = held_file.relative_to(DIR).parts
    return ROOT / "mods" / mod / "src/main/resources/data" / ns / "exile/bestiary" / Path(*rest)


def pages():
    """Entity id -> the held page's file."""
    out = {}
    for p in sorted(DIR.glob("*/*/**/*.json")):
        out[json.loads(p.read_text())["entity"]] = p
    return out


def entities():
    """The ids of the creatures whose pages are held."""
    return set(pages())


def names():
    """What only held creatures are filed under: their ids, and each name at any rank (species up to kingdom) that
    no other creature bears. Notes and accounts filed under one of these would show on no shipped page."""
    held = entities()
    with open(HERE / "genera.csv", newline="") as f:
        above = {r["genus"]: {r["kingdom"], r["class"], r["order"], r["family"]} for r in csv.DictReader(f)}
    theirs, others = set(), set()
    with open(HERE / "species.csv", newline="") as f:
        for r in csv.DictReader(f):
            words = r["taxon"].split()
            ranks = {" ".join(words[:n]) for n in range(1, len(words) + 1)} | above.get(words[0], set())
            if r["entity"] in held:
                theirs |= ranks
            else:
                others |= ranks
    return held | (theirs - others)


def problems():
    out = []
    with open(HERE / "species.csv", newline="") as f:
        named = {r["entity"] for r in csv.DictReader(f)}
    for entity, p in pages().items():
        ns, _, path = entity.partition(":")
        rel = p.relative_to(DIR).parts
        if rel[1] != ns or "/".join(rel[2:]) != path + ".json":
            out.append(f"held page {p.relative_to(ROOT)} is not filed under its entity {entity}")
        if shipped_path(p).exists():
            out.append(f"{entity} is held and shipped: {shipped_path(p).relative_to(ROOT)}")
        if entity not in named:
            out.append(f"held page {entity} has no name in species.csv")
    return out


def find_shipped(entity):
    ns, _, path = entity.partition(":")
    return sorted(ROOT.glob(f"mods/*/src/main/resources/data/{ns}/exile/bestiary/{path}.json"))


def main(argv):
    if not argv or argv == ["--check"]:
        wrong = problems()
        for w in wrong:
            print("problem:", w)
        if not argv:
            for entity, p in sorted(pages().items()):
                print(entity, p.relative_to(ROOT))
        print(f"{len(pages())} bestiary page(s) held")
        return 1 if wrong else 0
    verb, ids = argv[0], argv[1:]
    if verb not in ("hold", "release") or not ids:
        print(__doc__)
        return 2
    held = pages()
    for entity in ids:
        if verb == "hold":
            found = find_shipped(entity)
            if len(found) != 1:
                print(f"{entity}: {len(found)} shipped pages, nothing moved")
                return 1
            src = found[0]
            mod = src.relative_to(ROOT / "mods").parts[0]
            ns, _, path = entity.partition(":")
            dst = DIR / mod / ns / (path + ".json")
        else:
            if entity not in held:
                print(f"{entity}: not held, nothing moved")
                return 1
            src, dst = held[entity], shipped_path(held[entity])
        if dst.exists():
            print(f"{entity}: {dst.relative_to(ROOT)} is already there, nothing moved")
            return 1
        dst.parent.mkdir(parents=True, exist_ok=True)
        src.rename(dst)
        print(f"{verb}: {entity} -> {dst.relative_to(ROOT)}")
    print("now run tools/bestiary/gen_systema.py and tools/bestiary/gen_accounts.py")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
