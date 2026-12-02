#!/usr/bin/env python3
"""Checks that species, backgrounds, boons and flaws agree with each other and with the code (docs/characters.md).

Run from anywhere: python3 tools/skills/check_traits.py. Prints what is wrong and exits 1, or says what it checked.
"""

import json
import sys
from collections import Counter
from pathlib import Path

from player_text import NOT_FOR_PLAYERS

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "mods/exile-core/src/main"
DATA = CORE / "resources/data/exile_core/exile"
# Backgrounds whose boons are drawn when the character is made.
DRAWS = {"unremembered"}


def load(path):
    return json.loads((DATA / path).read_text(encoding="utf-8"))


def verbs(entry):
    return (entry.get("effects") or entry).get("verbs", [])


def main():
    wrong = []

    def need(ok, what):
        if not ok:
            wrong.append(what)

    feats = {f["id"]: f for f in load("feats/feats.json")["feats"]}
    levers = load("characters/feats.json")["feats"]
    flaws = {f["id"]: f for f in load("characters/flaws.json")["flaws"]}
    species = {s["id"]: s for s in load("characters/species.json")["species"]}
    backgrounds = {b["id"]: b for b in load("backgrounds/landfall.json")["backgrounds"]}
    icons = load("perk_icons/icons.json")["icons"]
    skills = {p.stem for p in (DATA / "skills").glob("*.json")}
    java = "\n".join(p.read_text(encoding="utf-8") for p in (CORE / "java").rglob("*.java"))

    for fid, f in feats.items():
        need(fid in levers or f'"{fid}"' in java, f"boon {fid}: nothing carries it out")
        need(fid in icons, f"boon {fid}: no icon")
    need(set(levers) <= set(feats), f"levers for no boon: {sorted(set(levers) - set(feats))}")
    # A perk's icon is keyed skill.perk, a boon's by its bare id.
    need({k for k in icons if "." not in k} <= set(feats), "an icon for no boon")

    for fid, f in flaws.items():
        need(f.get("effects"), f"flaw {fid}: does nothing")
        need(set(f.get("spares", [])) <= set(species), f"flaw {fid}: spares an unknown species")
    for kind, table in (("boon", levers), ("flaw", flaws), ("species", species)):
        for eid, e in table.items():
            for v in verbs(e):
                need(f'"{v}"' in java, f"{kind} {eid}: verb {v} has no code")

    for sid, s in species.items():
        need(set(s["recommended"]) <= set(backgrounds), f"species {sid}: recommends an unknown background")
    for bid, b in backgrounds.items():
        need(set(b.get("head_start", [])) <= skills, f"background {bid}: unknown skill")
        need((bid in DRAWS) == (not b.get("boon")), f"background {bid}: boon")
        need(not b.get("boon") or b["boon"] in feats, f"background {bid}: unknown boon {b.get('boon')}")
        f = flaws.get(b["flaw"])
        need(f, f"background {bid}: unknown flaw {b['flaw']}")
        need(f and b["flaw_text"] == f"{f['name']}. {f['text']}", f"background {bid}: flaw_text isn't the flaw's")
    owners = Counter(b["boon"] for b in backgrounds.values() if b.get("boon"))
    need(set(owners) == set(feats) and max(owners.values()) == 1, f"boons and backgrounds don't pair off: "
         f"{sorted(set(feats) - set(owners))} unowned, {sorted(k for k, n in owners.items() if n > 1)} shared")

    for kind, table, keys in (("boon", feats, ("text",)), ("flaw", flaws, ("text",)), ("background", backgrounds, ("kit_text",)),
                              ("species", species, ("text", "verb_text", "price_text"))):
        for eid, e in table.items():
            for k in keys:
                need(not NOT_FOR_PLAYERS.search(e.get(k, "")), f"{kind} {eid}: a design note in {k}: {e.get(k)!r}")

    for w in wrong:
        print(w)
    if not wrong:
        print(f"{len(feats)} boons, {len(flaws)} flaws, {len(species)} species and {len(backgrounds)} backgrounds agree.")
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main())
