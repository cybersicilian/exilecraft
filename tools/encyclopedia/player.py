"""The player pass over the Compendium's chapters (#741, #839).

Skills are discovery-first (docs/progression/DESIGN-CALLS.md): the player book names no skill, perk, branch or feat.
The chapters are exports of the design document, which keeps the names, so the pass runs at build time from
book.json's "player" block and a re-export never undoes it:

    "player": {
      "columns": ["Skill"],                       # table columns dropped wherever they appear
      "drop": {"alchemy.md": ["The Alchemy skill"]},   # sections dropped by heading (to the next heading as high)
      "replace": {"alchemy.md": [["old", "new"], ...]}  # literal rewrites; "…" in old matches anything up to the rest
    }

An edit that no longer matches is reported, so a re-export that moved the text shows up in --check.
`mentions` finds what is still named, from Exile Core's skill data (skills/*.json: skill, branch and perk names).
"""
from __future__ import annotations

import json
import re
from pathlib import Path

SKILLS = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/data/exile_core/exile/skills"
HEADING = re.compile(r"^(#+)\s+(.*?)\s*$")


def names(folder: Path = SKILLS) -> tuple[list[str], list[str]]:
    """(skill names, branch and perk names) from the skill data, longest first so a regex prefers the longer name."""
    skills, perks = set(), set()
    for f in folder.glob("*.json"):
        d = json.loads(f.read_text(encoding="utf-8"))
        skills.add(d.get("root", {}).get("name") or d["skill"].replace("_", " ").title())
        for b in d.get("branches", []):
            perks.add(b["name"])
            perks.update(n["name"] for n in b.get("nodes", []))
    def order(s: set[str]) -> list[str]:
        return sorted(s, key=lambda n: (-len(n), n))
    return order(skills), order(perks - skills)


def mention_re(folder: Path = SKILLS) -> re.Pattern:
    """A skill named with its level, XP, perks or the word skill, owning a named thing ("Engineering's Hand Crank")
    or in brackets ("(Summoning)");
    a branch or perk named as one; the old Skills and perks tab."""
    skills, perks = names(folder)
    alt = lambda xs: "|".join(map(re.escape, xs))  # noqa: E731
    return re.compile(
        rf"\b(?:{alt(skills)})(?:'s)? (?:skill|levels?(?: \d+)?|XP|perks?|branch|flat bonus|\d+)\b|\b(?:{alt(skills)})'s [A-Z]\w+|\((?:{alt(skills)})\)"
        rf"|\b(?:{alt(perks)}) (?:perks?|branch)\b|\bSkills and perks tab\b|\*\*Skills?:\*\*")


def mentions(text: str, pattern: re.Pattern) -> list[tuple[int, str]]:
    return [(i, m.group(0)) for i, line in enumerate(text.split("\n"), 1) for m in pattern.finditer(line)]


def _drop_sections(lines: list[str], headings: list[str], miss: list[str]) -> list[str]:
    out, skip, found = [], 0, set()
    for line in lines:
        h = HEADING.match(line)
        if h and skip and len(h.group(1)) <= skip:
            skip = 0
        if h and not skip and h.group(2) in headings:
            skip = len(h.group(1))
            found.add(h.group(2))
        if not skip:
            out.append(line)
    miss += [f"section {t!r}" for t in headings if t not in found]
    return out


def _drop_columns(lines: list[str], columns: set[str]) -> list[str]:
    out, cut = [], []
    for i, line in enumerate(lines):
        if not line.startswith("|"):
            cut = []
            out.append(line)
            continue
        cells = line.strip().strip("|").split("|")
        if not (i and lines[i - 1].startswith("|")):  # a table's header row says which columns go
            cut = [j for j, c in enumerate(cells) if c.strip() in columns]
        if cut:
            line = "| " + " | ".join(c.strip() for j, c in enumerate(cells) if j not in cut) + " |"
        out.append(line)
    return out


def _replace(text: str, old: str, new: str) -> str | None:
    pat = ".*?".join(map(re.escape, old.split("…")))
    out, n = re.subn(pat, lambda _m: new, text, count=1, flags=re.S)
    return out if n else None


def apply(conf: dict, file: str, text: str) -> tuple[str, list[str]]:
    """The chapter's text after the player pass, and the edits that found nothing to change."""
    miss: list[str] = []
    lines = text.replace("\r\n", "\n").split("\n")
    lines = _drop_sections(lines, conf.get("drop", {}).get(file, []), miss)
    lines = _drop_columns(lines, set(conf.get("columns", [])))
    text = "\n".join(lines)
    for old, new in conf.get("replace", {}).get(file, []):
        done = _replace(text, old, new)
        if done is None:
            miss.append(f"replace {old[:60]!r}")
        else:
            text = done
    return text, miss
