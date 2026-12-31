#!/usr/bin/env python3
"""Writes Exile Core's skills, backgrounds and feats tables from the design tab's markdown export.

SUPERSEDED for skills and backgrounds (#548): the 30-skill tables come from gen_skills_30.py, and the tab's export no
longer has the headings this reads. Kept for its feats table and as the record of how the 21 files were first made.

Reads tools/encyclopedia/src/skills-and-perks.md (the Skills and perks tab) and writes, under
mods/exile-core/src/main/resources/data/exile_core/exile/:

- skills/<skill>.json for all 21 skills (schema read by SkillTable.Skills.parse: skill, area, trained_by, stations,
  root {name, text}, bonuses [{stat, at99, text}], unlocks [{level, text}], branches [{id, name, nodes [{id, name,
  text, level}]}]);
- backgrounds/landfall.json (schema read by SkillTable.Backgrounds);
- feats/feats.json ({"feats": [{id, name, text}]}, read by SkillTable.FeatList).

Rerun it whenever the tab changes:  python3 tools/skills/gen_skills.py
Stat ids are code-facing and fixed here (STATS); only their level-99 figures come from the tab, so renaming a bonus in
the tab never breaks a system that reads it. A skill row with a different number of bonuses than STATS fails loudly.
"""

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MD = ROOT / "tools/encyclopedia/src/skills-and-perks.md"
OUT = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"

AREAS = {
    "settle": ["mining", "logging", "farming", "fishing", "exploration", "trade", "agility"],
    "make": ["smithing", "engineering", "arcana", "alchemy", "cooking", "construction", "tailoring"],
    "fight": ["blades", "blunt", "polearms", "archery", "channeling", "summoning", "defense"],
}
BRANCH_LEVELS = [15, 30, 50, 70, 90]  # the tab's levels; the files take ladder.py's

# (stat id, tooltip text) per skill, in the order the tab lists the bonuses. Ids are what code reads.
STATS = {
    "mining": [("mining.dig_speed", "digging speed"), ("mining.hand_ore", "ore from hand mining")],
    "logging": [("logging.fell_speed", "felling and bucking speed"), ("logging.logs", "logs")],
    "farming": [("farming.yield", "crop and animal yield"), ("farming.breeding", "breeding success")],
    "fishing": [("fishing.power", "fishing power"), ("fishing.bite_speed", "faster bites")],
    "exploration": [("exploration.bestiary", "bestiary fill speed"), ("exploration.finds", "chance a chest you open first holds one more of a find")],
    "trade": [("trade.prices", "better prices"), ("trade.relationships", "faster relationships with townsfolk")],
    "agility": [("agility.move_speed", "movement speed"), ("agility.stamina_cost", "less stamina per move")],
    "smithing": [("smithing.quality", "quality grades on forged parts"), ("smithing.heat_retention", "forge heat retention")],
    "engineering": [("engineering.machine_speed", "speed on factory machines you build or open (Manifold's machines)"), ("engineering.spare_parts", "spare parts at engineering stations")],
    "arcana": [("arcana.resonance_output", "Resonance Coil output: more energy from each mB of a coil you build"), ("arcana.enchant_cost", "less Resonance per enchantment")],
    "alchemy": [("alchemy.brew_strength", "brew strength and duration"), ("alchemy.catch_radius", "node catch distance")],
    "cooking": [("cooking.quality", "quality grades on dishes"), ("cooking.waste", "less waste")],
    "construction": [("construction.furniture_value", "furniture value"), ("construction.material", "less material per piece")],
    "tailoring": [("tailoring.dye", "chance a pattern woven at the loom leaves its dye"), ("tailoring.thread", "less thread and hide")],
    "blades": [("blades.damage", "damage with blades"), ("blades.attack_speed", "attack speed")],
    "blunt": [("blunt.damage", "damage with blunt weapons"), ("blunt.attack_speed", "attack speed")],
    "polearms": [("polearms.damage", "damage with polearms"), ("polearms.attack_speed", "attack speed")],
    "archery": [("archery.damage", "bow damage"), ("archery.draw_speed", "draw speed")],
    "channeling": [("channeling.spell_damage", "spell damage"), ("channeling.cast_speed", "cast speed")],
    "summoning": [("summoning.construct_damage", "construct damage"), ("summoning.construct_hold", "constructs hold together longer")],
    "defense": [("defense.armor_efficiency", "armour efficiency"), ("defense.block", "block strength")],
}


def snake(text, limit=None):
    s = re.sub(r"[^a-z0-9]+", "_", text.lower()).strip("_")
    if limit:
        s = s[:limit].strip("_")
    return s


def clean(text):
    return text.replace("×", "x").strip()


def section(md, heading):
    """The body under a markdown heading line, up to the next heading of the same or higher level."""
    level = len(heading) - len(heading.lstrip("#"))
    lines = md.split("\n")
    for i, line in enumerate(lines):
        if line.strip() == heading:
            body = []
            for l in lines[i + 1:]:
                m = re.match(r"^(#+) ", l)
                if m and len(m.group(1)) <= level:
                    break
                body.append(l)
            return "\n".join(body)
    raise SystemExit(f"heading not found: {heading}")


def tables(text):
    """Every markdown table in text, as lists of rows (header row dropped)."""
    out, cur = [], []
    for line in text.split("\n") + [""]:
        if line.startswith("|"):
            cur.append([c.strip() for c in line.strip().strip("|").split("|")])
        elif cur:
            out.append([r for r in cur[2:]])
            cur = []
    return out


def table_after(text, marker):
    i = text.index(marker)
    return tables(text[i:])[0]


def unlocks(cell):
    """'1 stone and copper. 10 Ultimine 3 blocks. ...' -> [{level, text}]."""
    parts = re.split(r"(?:^|(?<=\.)\s+)(\d{1,2})\s+", cell.strip())
    out = []
    for i in range(1, len(parts) - 1, 2):
        text = clean(parts[i + 1]).rstrip(".").strip()
        out.append({"level": int(parts[i]), "text": text})
    return out


def figure(part):
    """'+50% digging speed' -> 0.5; '+2 quality grades' -> 2; '+30 fishing power' -> 30."""
    m = re.search(r"(\d+(?:\.\d+)?)\s*(%?)", part)
    if not m:
        raise SystemExit(f"no figure in bonus: {part}")
    v = float(m.group(1))
    if m.group(2) == "%":
        v = round(v / 100, 4)
    return int(v) if v == int(v) and not m.group(2) else v


RANKS = json.loads((Path(__file__).resolve().parent / "importance.json").read_text(encoding="utf-8"))["ranks"]


def main():
    md = MD.read_text(encoding="utf-8")
    title = {s: s.capitalize() for a in AREAS.values() for s in a}

    # What trains each skill, its stations and fixed unlocks.
    rows = {}
    for area, heading in (("settle", "### Settle"), ("make", "### Make")):
        for r in tables(section(md, heading))[0]:
            rows[snake(r[0])] = {"trained_by": r[1], "stations": r[2], "unlocks": unlocks(r[3])}
    for r in tables(section(md, "### Fight"))[0]:
        rows[snake(r[0])] = {"trained_by": r[1], "stations": "None", "unlocks": unlocks(r[2])}

    # Flat bonuses at 99.
    bonuses = {}
    for r in tables(section(md, "### Flat bonuses from skill level"))[0]:
        parts = [p.strip() for p in r[1].split(";")]
        for name in r[0].split(","):
            sk = snake(name)
            if len(parts) != len(STATS[sk]):
                raise SystemExit(f"{sk}: the tab lists {len(parts)} bonuses, STATS has {len(STATS[sk])}")
            bonuses[sk] = [{"stat": stat, "at99": figure(p), "text": text} for (stat, text), p in zip(STATS[sk], parts)]

    # Perk trees.
    branches = {s: [] for s in title}

    def add_branch(sk, name, cells):
        if len(cells) != len(BRANCH_LEVELS):
            raise SystemExit(f"{sk}/{name}: {len(cells)} nodes, expected {len(BRANCH_LEVELS)}")
        nodes = []
        for level, cell in zip(BRANCH_LEVELS, cells):
            nname, _, ntext = cell.partition(":")
            nodes.append({"id": snake(nname), "name": clean(nname), "text": clean(ntext), "level": level})
        branches[sk].append({"id": snake(name), "name": name, "nodes": nodes})

    perk_md = section(md, "## Perk trees")
    for sk in title:
        if sk in AREAS["fight"]:
            continue
        for r in tables(section(perk_md, "### " + title[sk]))[0]:
            add_branch(sk, r[0], r[1:])
    for r in tables(section(perk_md, "### Combat skills"))[0]:
        add_branch(snake(r[0]), r[1], r[2:])

    (OUT / "skills").mkdir(parents=True, exist_ok=True)
    for area, skills in AREAS.items():
        for sk in skills:
            if sk not in rows or sk not in bonuses or len(branches[sk]) != 3:
                raise SystemExit(f"{sk}: missing rows, bonuses or three branches in the tab")
            name = title[sk]
            doc = {
                "skill": sk,
                "area": area,
                "importance": RANKS.get(sk, 3),   # tools/skills/importance.json (skill-importance.md)
                "trained_by": rows[sk]["trained_by"],
                "stations": rows[sk]["stations"],
                "root": {"name": name,
                         "text": f"Free: names {name} as a skill you're working at and opens its three branches"},
                "bonuses": bonuses[sk],
                "unlocks": rows[sk]["unlocks"],
                "branches": branches[sk],
            }
            (OUT / "skills" / f"{sk}.json").write_text(json.dumps(doc, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    # Backgrounds.
    bgs = []
    for r in tables(section(md, "## Starting backgrounds"))[0]:
        name, head, trait, flaw = r[0], r[1], r[2], r[3]
        fname, _, ftext = flaw.partition(":")
        bgs.append({
            "id": snake(name),
            "name": name,
            "head_start": [snake(h) for h in head.split(",")],
            "trait": snake(trait, 32),
            "trait_text": trait,
            "flaw": snake(fname),
            "flaw_text": ftext.strip(),
        })
    for b in bgs:
        for h in b["head_start"]:
            if h not in title:
                raise SystemExit(f"background {b['id']}: unknown skill {h}")
    (OUT / "backgrounds").mkdir(parents=True, exist_ok=True)
    (OUT / "backgrounds/landfall.json").write_text(json.dumps({"backgrounds": bgs}, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    # Feats.
    feats = [{"id": snake(r[0]), "name": r[0], "text": r[1]}
             for r in table_after(md, "**Every tenth level gives a feat.**")]
    (OUT / "feats").mkdir(parents=True, exist_ok=True)
    (OUT / "feats/feats.json").write_text(json.dumps({"feats": feats}, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    print(f"{sum(len(s) for s in AREAS.values())} skills, {sum(len(b) for b in branches.values())} branches, "
          f"{len(bgs)} backgrounds, {len(feats)} feats", file=sys.stderr)


if __name__ == "__main__":
    main()
