#!/usr/bin/env python3
"""Every skill's flat bonuses (passives) from tools/skills/passives.json: the rows, their checks, and the design table.

passives.json is the one source for the "bonuses" array of each data/exile_core/exile/skills/<skill>.json. Its rules and
standard figures are in docs/progression/passives.md, whose table this script also writes. A skill passives.json does
not list keeps the bonuses its own file has (a skill another piece of work is still adding).

    python3 tools/skills/passives.py            # writes the bonuses arrays and docs/progression/passives.md
    python3 tools/skills/passives.py --check    # fails if either would change, or a row breaks a rule below

The generators (gen_skills_30.py, gen_skills_niche.py) get the same rows through player_text.apply, so a rerun keeps
them. Only the bonuses array is rewritten here; every other key of a skill file stays as it is.
"""

import copy
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
SOURCE = HERE / "passives.json"
SKILLS = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/skills"
DOC = ROOT / "docs/progression/passives.md"
TABLE = json.loads(SOURCE.read_text(encoding="utf-8"))["skills"]

# The fields each kind reads (besides stat, at99, text, kind); Exile Core's skills/passive/Passive.java reads the same.
FIELDS = {
    "custom": {"pending"},
    "attribute": {"attribute", "op", "per", "when", "on"},
    "harm": {"damage", "from", "when", "to"},
    "damage": {"damage", "to", "when", "by"},
    "drops": {"blocks", "mobs", "except", "ripe", "no_silk"},
    "break_speed": {"tool", "when"},
    "use_speed": {"items"},
    "heal": {"when"},
    "unseen": {"by", "when"},
    "launch": {"shots"},
    "stamina": {"when", "regen", "by"},
    "wear": {"items"},
    "effect_time": {"effects", "per", "when"},
    "save": {"outputs"},
}
# The conditions a "when" may name (skills/passive/Cue.java); "wearing:<item tag>" takes a tag.
CUES = {"night", "dark", "underground", "storm", "hurt", "dying", "hungry", "still", "sprinting", "crawling", "gliding",
        "on_ice", "offroad", "passenger", "building", "hunted", "cursed", "head", "improvised", "toolless", "own",
        "unseen", "trap", "unaware", "bigger", "hostile"}
# The figure at 99 by family and the skill's importance rank (docs/progression/passives.md, "Figures follow the rank"):
# ranks 1 to 3 take the first, rank 4 the second, rank 5 the third. Pillars and majors reach widely at the standard
# figure; minor and flavour skills reach one case and earn more in it.
LADDER = {
    "work": (0.5, 0.75, 1.0),      # digging speed with the skill's tool
    "yield": (0.5, 0.75, 1.0),     # chance of one more drop
    "use": (0.4, 0.5, 0.6),        # time taken off eating and drinking
    "damage": (0.5, 0.75, 1.0),    # damage of a class or against one kind of foe
    "edge": (0.3, 0.45, 0.6),      # damage under a condition
    "guard": (0.15, 0.2, 0.3),     # harm taken off everything
    "ward": (0.3, 0.45, 0.6),      # harm taken off one source or under a condition
    "aura": (0.2, 0.3, 0.4),       # for allies within 8 blocks
    "stamina": (0.4, 0.6, 0.8),
    "move": (0.2, 0.25, 0.3),      # movement speed, which is strong, so it steps least
    "unseen": (0.4, 0.5, 0.6),
    "wear": (0.5, 0.6, 0.75),
    "effect": (0.4, 0.5, 0.6),
    "save": (0.3, 0.4, 0.5),
    "heal": (0.3, 0.4, 0.5),
    "launch": (0.3, 0.4, 0.5),
}
KIND_FAMILY = {"break_speed": "work", "drops": "yield", "use_speed": "use", "unseen": "unseen", "wear": "wear",
               "effect_time": "effect", "save": "save", "heal": "heal", "launch": "launch"}
ATTRIBUTE_FAMILY = {"minecraft:generic.movement_speed": "move", "minecraft:generic.fall_damage_multiplier": "ward"}
_RANKS_FILE = HERE / "importance.json"
RANKS = json.loads(_RANKS_FILE.read_text(encoding="utf-8"))["ranks"] if _RANKS_FILE.exists() else {}


def family(b):
    """The row's figure family, or None for a count or a system's own number (a custom row names its own)."""
    kind = b["kind"]
    if kind == "custom":
        return b.get("family")
    if b.get("to") == "allies" or b.get("by") == "allies":
        return "aura"
    if kind == "damage":
        return "edge" if b.get("when") else "damage"
    if kind == "harm":
        return "ward" if any(k in b for k in ("damage", "from", "when", "to")) else "guard"
    if kind == "stamina":
        return "stamina"
    if kind == "attribute":
        return ATTRIBUTE_FAMILY.get(b["attribute"])
    return KIND_FAMILY.get(kind)


def rank(skill):
    """The skill's importance rank (tools/skills/importance.json, else its own file's, else 3)."""
    if skill in RANKS:
        return RANKS[skill]
    f = SKILLS / f"{skill}.json"
    return json.loads(f.read_text(encoding="utf-8")).get("importance", 3) if f.exists() else 3


def standard(b, skill):
    """The figure the ladder gives this row, or None when it keeps its own."""
    fam = family(b)
    return None if fam is None else LADDER[fam][max(0, min(rank(skill), 5) - 3)]
KIND_WORDS = {"custom": "its system", "attribute": "attribute", "harm": "less harm", "damage": "more damage",
              "drops": "one more drop", "break_speed": "dig speed", "use_speed": "use speed", "heal": "healing",
              "unseen": "noticed later", "launch": "shot speed", "stamina": "stamina", "wear": "no wear",
              "effect_time": "effect time", "save": "ingredient back"}
AREAS = [("settle", "Settle"), ("make", "Make"), ("fight", "Fight"), ("odd", "Odd jobs"), ("super", "Superskills")]


def rows(skill):
    """The bonus rows for a skill, or None when passives.json doesn't list it."""
    return copy.deepcopy(TABLE[skill]) if skill in TABLE else None


def apply(d):
    """Puts the skill's passives.json rows in place of its bonuses; a skill not listed keeps its own."""
    mine = rows(d["skill"])
    if mine is not None:
        d["bonuses"] = [{k: v for k, v in b.items() if k != "family"} for b in mine]
    return d


def problems():
    """Every row that breaks a rule, as lines."""
    out, seen = [], set()
    for skill, rs in TABLE.items():
        if not rs:
            out.append(f"{skill}: no bonus")
        for b in rs:
            stat, kind, at99 = b["stat"], b.get("kind"), b["at99"]
            if not stat.startswith(skill + "."):
                out.append(f"{stat}: not a {skill} stat")
            if stat in seen:
                out.append(f"{stat}: twice")
            seen.add(stat)
            if kind not in FIELDS:
                out.append(f"{stat}: unknown kind {kind!r}")
                continue
            extra = set(b) - {"stat", "at99", "text", "kind"} - FIELDS[kind] - ({"family"} if kind == "custom" else set())
            if extra:
                out.append(f"{stat}: {kind} reads no {sorted(extra)}")
            for cue in b.get("when", []):
                if cue.split(":")[0] not in CUES | {"wearing"}:
                    out.append(f"{stat}: unknown cue {cue!r}")
            if b.get("family") is not None and b["family"] not in LADDER:
                out.append(f"{stat}: unknown family {b['family']!r}")
            elif (want := standard(b, skill)) is not None and abs(at99 - want) > 1e-9:
                out.append(f"{stat}: rank {rank(skill)} {family(b)} is {want}, not {at99}")
            if not 0 < at99 < 1.5 and not at99 >= 2:
                out.append(f"{stat}: {at99} reads neither as a share (under 1.5) nor a count (2 or more)")
            if not b["text"] or b["text"].endswith("."):
                out.append(f"{stat}: text should be a phrase, with no full stop")
    return out


def figure(at99):
    return f"+{at99:g}" if at99 >= 2 else f"{at99 * 100:g}%"


def doc_table():
    """The generated half of docs/progression/passives.md: every skill's rows, by area."""
    area = {}
    for f in sorted(SKILLS.glob("*.json")):
        d = json.loads(f.read_text(encoding="utf-8"))
        area[d["skill"]] = d.get("area", "odd")
    lines = [MARK, ""]
    for key, title in AREAS:
        skills = sorted(s for s in TABLE if area.get(s, "odd") == key)
        if not skills:
            continue
        lines += [f"### {title}", "", "| Skill | Rank | At 99 | Bonus | Family | Read by |",
                  "| --- | --- | --- | --- | --- | --- |"]
        for s in skills:
            for b in TABLE[s]:
                how = KIND_WORDS[b["kind"]] + (f" (waiting, {b['pending']})" if "pending" in b else "")
                lines.append(f"| {s.replace('_', ' ').capitalize()} | {rank(s)} | {figure(b['at99'])} | {b['text']} | "
                             f"{family(b) or 'own'} | {how} |")
        lines.append("")
    return "\n".join(lines)


MARK = "<!-- Generated by tools/skills/passives.py from tools/skills/passives.json; edit the JSON, not this table. -->"


def main():
    check = "--check" in sys.argv
    bad = problems()
    if bad:
        raise SystemExit("passives.json:\n  " + "\n  ".join(bad))
    from gen_skills_30 import dump  # noqa: E402  (the skill files' own format)
    stale = []
    for f in sorted(SKILLS.glob("*.json")):
        text = f.read_text(encoding="utf-8")
        d = json.loads(text)
        new = dump(apply(d))
        if new != text:
            stale.append(f)
            if not check:
                f.write_text(new, encoding="utf-8")
    head = DOC.read_text(encoding="utf-8").split(MARK)[0] if DOC.exists() else ""
    doc = head + doc_table()
    if not DOC.exists() or DOC.read_text(encoding="utf-8") != doc:
        stale.append(DOC)
        if not check:
            DOC.write_text(doc, encoding="utf-8")
    if check and stale:
        raise SystemExit("out of date (run tools/skills/passives.py): " + ", ".join(p.name for p in stale))
    unlisted = sorted(json.loads(f.read_text(encoding="utf-8"))["skill"] for f in SKILLS.glob("*.json")
                      if json.loads(f.read_text(encoding="utf-8"))["skill"] not in TABLE)
    if unlisted:
        print(f"not in passives.json (they keep their own bonuses): {', '.join(unlisted)}", file=sys.stderr)
    if not check:
        print(f"{len(stale)} files changed", file=sys.stderr)


if __name__ == "__main__":
    sys.path.insert(0, str(HERE))
    main()
