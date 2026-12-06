"""Lays player_text.json's wording over a skill file: what the Ledger prints, where the docs hold design notes."""

import json
import re
from pathlib import Path

import passives

TEXT = json.loads((Path(__file__).resolve().parent / "player_text.json").read_text(encoding="utf-8"))
# Each perk's tooltip guide, {"skill.node": {"needs": what to hold or stand at ("" for nothing), "how": how to use it,
# "effects": optional passive-engine rows at a flat "value" (docs/progression/passives.md, "Perk effects")}}
# (PerkGuide in Exile Core; tools/skills/perk_guides.py lays it over the tables without regenerating them).
GUIDES = json.loads((Path(__file__).resolve().parent / "perk_guides.json").read_text(encoding="utf-8"))


def guide(skill, node):
    """Writes a perk node's needs and how from perk_guides.json, when it has them."""
    g = GUIDES.get(f"{skill}.{node['id']}")
    if g:
        node["needs"], node["how"] = g["needs"], g["how"]
        if "effects" in g:
            node["effects"] = g["effects"]


# What a player must never read: issue and design-call numbers, acts, code and data names.
NOT_FOR_PLAYERS = re.compile(r"#\d|\bR\d+\b|\bActs? \d|stamina tick|\.json|\bevents?\b(?= )|vanilla|`|_")


def apply(d):
    """Overwrites the skill file's player lines in place; fails on a missing or leftover design note."""
    skill = d["skill"]
    if skill not in TEXT["trained_by"]:
        raise SystemExit(f"{skill}: no trained_by in tools/skills/player_text.json")
    d["trained_by"] = TEXT["trained_by"][skill]
    d["stations"] = TEXT["stations"].get(skill, d["stations"])
    levels = TEXT["unlocks"].get(skill, {})
    missing = set(levels) - {str(u["level"]) for u in d["unlocks"]}
    if missing:
        raise SystemExit(f"{skill}: no unlock at {sorted(missing)}")
    for u in d["unlocks"]:
        u["text"] = levels.get(str(u["level"]), u["text"])
    # The bonus rows, wording included, come from passives.json; only a skill it doesn't list takes wording from here.
    passives.apply(d)
    if passives.rows(skill) is None:
        for b in d["bonuses"]:
            b["text"] = TEXT["bonuses"].get(b["stat"], b["text"])
    for n in (n for br in d["branches"] for n in br["nodes"]):
        n["text"] = TEXT["perks"].get(f"{skill}.{n['id']}", n["text"])
        guide(skill, n)
    lines = [d["trained_by"], d["stations"]] + [x["text"] for x in d["unlocks"] + d["bonuses"]]
    lines += [n[k] for br in d["branches"] for n in br["nodes"] for k in ("text", "needs", "how") if k in n]
    for line in lines:
        if NOT_FOR_PLAYERS.search(line):
            raise SystemExit(f"{skill}: a design note in player text: {line!r}")
    return d
