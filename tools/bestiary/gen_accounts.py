#!/usr/bin/env python3
"""Generate the Bestiary's words: each creature's account, the notes pointed at its anatomy, and the traits' names.

  accounts.csv   of,account          (of: a scientific name, for every page of that taxon; or an entity id, for one page)
  anatomy.csv    of,part,term,note   (of: an entity id, or a name at any rank, species up to kingdom; part: one of PARTS)
  traits.csv     id,name,meaning     (id: a BodyTrait's)

Writes assets/exile_bestiary/lang/en_us.json in Exile Core: one exile_bestiary.account.<namespace>.<path> per page,
one exile_bestiary.anatomy.<of>.<part> per note, and exile_bestiary.trait.<id> with .meaning per trait. BestiaryPage shows the account with the LORE field; BestiaryAnatomy
points the notes at the sketch, the closest rank's first. Usage:

  python3 tools/bestiary/gen_accounts.py            write the lang file
  python3 tools/bestiary/gen_accounts.py --check    exit 1 if it is stale, or a page lacks an account or three notes, a
                                                    text speaks of drops, or a trait has no name

A page held until its creature exists (held.py) gets no account, and the notes filed under it alone (its id, or a
species or genus no shipped creature bears) are left out; the rows stay in the tables for the day it is released.
"""
import csv
import json
import re
import sys
from pathlib import Path

import held

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
CORE = ROOT / "mods/exile-core/src/main/resources/assets"
TRAITS = ROOT / "mods/exile-core/src/main/java/com/cybersicilian/exile_core/bestiary/BodyTrait.java"
OUT = CORE / "exile_bestiary/lang/en_us.json"
PARTS = "head eye mouth neck arm wing back belly leg foot tail".split()  # BestiaryAnatomy.Part
NOTES = 3
DROPS = re.compile(r"\b(drops?|dropped|loot\w*|yields?)\b", re.I)


def ranks(entity, taxa, genera):
    """What a page's notes may be filed under: its id, its names from the species up, then the tree over its genus."""
    name = taxa.get(entity, "").split()
    if not name:
        return [entity]
    return [entity, " ".join(name), " ".join(name[:2]), name[0]] + genera.get(name[0], [])[::-1]


def main():
    with open(HERE / "accounts.csv", newline="") as f:
        accounts = {}
        for row in csv.DictReader(f):
            if None in row or not (row["account"] or "").strip():
                sys.exit(f"malformed or empty account: {row['of']}")
            accounts[row["of"]] = row["account"]
    with open(HERE / "anatomy.csv", newline="") as f:
        anatomy = {(row["of"], row["part"]): f"{row['term']}: {row['note']}" for row in csv.DictReader(f)}
    systema = json.loads((CORE / "exile_core/systema.json").read_text())
    taxa, genera = systema["entities"], systema["genera"]
    pages = sorted(json.loads(p.read_text())["entity"]
                   for p in ROOT.glob("mods/*/src/main/resources/data/*/exile/bestiary/**/*.json"))
    lang, used, wrong = {}, set(), []
    for entity in pages:
        key = entity if entity in accounts else taxa.get(entity)
        if key in accounts:
            used.add(key)
            lang["exile_bestiary.account." + entity.replace(":", ".").replace("/", ".")] = accounts[key]
        else:
            wrong.append(f"no account: {entity} ({taxa.get(entity, 'no name')})")
        noted = {part for of in ranks(entity, taxa, genera) for part in PARTS if (of, part) in anatomy}
        if len(noted) < NOTES:
            wrong.append(f"{len(noted)} of {NOTES} anatomy notes: {entity} ({taxa.get(entity, 'no name')})")
    waiting = held.names()
    for (of, part), note in sorted(anatomy.items()):
        if part not in PARTS:
            wrong.append(f"no such part: {of}, {part}")
        if of in waiting:
            continue
        slug = of.lower().replace(":", ".").replace("/", ".").replace(" ", "_")
        lang[f"exile_bestiary.anatomy.{slug}.{part}"] = note
    with open(HERE / "traits.csv", newline="") as f:
        traits = {row["id"]: row for row in csv.DictReader(f)}
    for trait, row in traits.items():
        lang[f"exile_bestiary.trait.{trait}"] = row["name"]
        lang[f"exile_bestiary.trait.{trait}.meaning"] = row["meaning"]
    coded = {name.lower() for name in re.findall(r"^    ([A-Z_]+)\(Items\.", TRAITS.read_text(), re.M)}
    wrong += [f"trait in only one of traits.csv and BodyTrait: {trait}" for trait in sorted(coded ^ set(traits))]
    wrong += [f"speaks of drops: {k}: {v}" for k, v in lang.items() if DROPS.search(v)]
    text = json.dumps(lang, indent=2, ensure_ascii=False) + "\n"
    for line in wrong:
        print(line)
    for key in sorted(set(accounts) - used - waiting):
        print(f"unused account: {key}")
    if "--check" in sys.argv:
        stale = not OUT.exists() or OUT.read_text() != text
        if stale:
            print("stale: run tools/bestiary/gen_accounts.py")
        return 1 if stale or wrong else 0
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(text)
    print(f"{len(used)} accounts for {len(pages)} pages, {len(anatomy)} notes, {len(traits)} traits;"
          f" {len(held.entities())} pages held")
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main())
