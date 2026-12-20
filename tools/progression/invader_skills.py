#!/usr/bin/env python3
"""Skill modifiers on the Apothic invaders, and a check of every skill attribute the elites and invaders name (#3425).

Apotheosis invaders (data/exile_core/apothic_invaders/<dimension>/<name>.json, #3410) are hand-written bosses. Each
gets one archetype here: a skill level and one of that archetype's mob-read stats, scaled by the invader's rarity.
Skill levels add their skill's flat bonuses through ExileSkills.bonus; the stats are the ones a mob actually uses
(attack damage by weapon class and spells in SkillEffects.onIncoming, harm taken in Passives.mobOwn, Affinities,
Hardiness and Sentinel armour), so no modifier is a dead number.

The script owns only the exile_core:skill_* modifiers of each invader tier: it replaces them and leaves every other
line as written. It also fails when an elite (data/exile_core/apothic_elites/) or invader names a skill level, stat
or hook that Exile Core does not register (SkillStats reads the stats from data/exile_core/exile/skills/*.json), or
one no mob reads: a stat only a player's system uses, a skill level with no such stat, or a hook.

    python3 tools/progression/invader_skills.py [--check]

--check writes nothing and exits 1 when an invader is stale or an id is unknown.
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
DATA = ROOT / "mods/exile-core/src/main/resources/data/exile_core"
SKILLS = DATA / "exile/skills"
INVADERS = DATA / "apothic_invaders"
ELITES = DATA / "apothic_elites"
SKILL_STATS = ROOT / "mods/exile-core/src/main/java/com/cybersicilian/exile_core/skills/SkillStats.java"
AFFINITIES = ROOT / "mods/exile-core/src/main/java/com/cybersicilian/exile_core/skills/Affinities.java"
PASSIVES = ROOT / "tools/skills/passives.json"
# Stats read off any living attacker or victim outside passives.json's damage/harm/heal rows and Affinities:
# a weapon class's damage and spell damage (SkillEffects.onIncoming; an unarmed mob's blow is Warrior's), armour
# efficiency (SkillEffects), harm taken and healing (Hardiness), fire harm (Arson.onBurn).
DIRECT_MOB_STATS = {"warrior.damage", "archery.damage", "throwing.damage", "gunnery.damage", "summoning.damage",
                    "channeling.spell_damage", "sentinel.armor_efficiency", "resilience.harm", "recovery.healing",
                    "arson.fire_damage"}
PREFIX = "exile_core:skill_"

# Invader (dimension/name) -> (skill whose levels it gets, the stat it leans on). A shot (arrow, fireball, wind
# charge) is Archery's and a blow Warrior's, armed or not (CombatEvents.skillFor, SkillEffects.onIncoming).
ARCHETYPES = {
    "biter_dimension/bombardier": ("corrosion", "corrosion.acid_harm"),
    "biter_dimension/charger": ("warrior", "warrior.damage"),
    "biter_dimension/tanker": ("resilience", "resilience.harm"),
    "core/hoplite": ("sentinel", "sentinel.armor_efficiency"),
    "core/larvikite_elemental": ("resilience", "resilience.harm"),
    "core/larvikite_golem": ("sentinel", "sentinel.armor_efficiency"),
    "delves/bogged": ("archery", "archery.damage"),
    "delves/drowned": ("warrior", "warrior.damage"),
    "delves/vindicator": ("warrior", "resilience.harm"),
    "glassmelt/kiln_stalker": ("emberskin", "emberskin.fire_harm"),
    "glassmelt/slag_raider": ("arson", "warrior.damage"),
    "long_noon/glint_hunter": ("archery", "archery.damage"),
    "long_noon/mirror_raider": ("spellshock", "spellshock.arcane_harm"),
    "stillwork/gear_raider": ("sentinel", "archery.damage"),
    "stillwork/pendulum_stalker": ("warrior", "warrior.damage"),
    "strikefields/arc_stalker": ("grounding", "grounding.lightning_harm"),
    "strikefields/spire_raider": ("grounding", "archery.damage"),
    "strikefields/stormhound": ("grounding", "warrior.damage"),
    "the_quiet/composer": ("spellshock", "warrior.damage"),
    "the_quiet/pest": ("rotproof", "rotproof.decay_harm"),
    "the_quiet/stalker": ("warrior", "warrior.damage"),
    "welkin/breeze": ("recovery", "recovery.healing"),
    "welkin/gale_rider": ("warrior", "warrior.damage"),
    "welkin/zephyr": ("shivering", "shivering.chill_gained"),
}

# Rarity -> (skill level range, share of the stat's level-99 bonus). Invaders are bosses, so they sit above the
# elites' 8-18 levels.
TIERS = {
    "apotheosis:uncommon": ((6, 12), (0.10, 0.20)),
    "apotheosis:rare": ((10, 18), (0.20, 0.30)),
    "apotheosis:epic": ((16, 26), (0.30, 0.45)),
    "apotheosis:mythic": ((24, 36), (0.45, 0.60)),
}


def registry():
    """The skill ids, stat ids (with their level-99 bonus) and hooks Exile Core registers."""
    skills, stats = set(), {}
    for p in sorted(SKILLS.glob("*.json")):
        d = json.loads(p.read_text(encoding="utf-8"))
        skills.add(d["skill"])
        for b in d.get("bonuses") or []:
            stats[b["stat"]] = b["at99"]
    src = SKILL_STATS.read_text(encoding="utf-8")
    hooks = {line.split('"')[1] for line in src.splitlines()
             if "public static final String" in line and '"' in line and "STAT_LINE" not in line}
    return skills, stats, hooks


def mob_read(stats):
    """The stats a non-player creature's modifiers change: everything else is a player's system."""
    read = {s for s in DIRECT_MOB_STATS if s in stats}
    for line in AFFINITIES.read_text(encoding="utf-8").splitlines():
        if "new Affinity(" in line:
            read.add(line.split('"')[3])
    for rows in json.loads(PASSIVES.read_text(encoding="utf-8"))["skills"].values():
        for r in rows:
            if r.get("kind") in ("damage", "harm", "heal") and not r.get("pending") \
                    and r.get("to") not in ("allies", "pets", "mount"):
                read.add(r["stat"])
    return read


def known(attribute, skills, stats, hooks):
    kind, _, rest = attribute[len(PREFIX):].partition(".")
    return {"level": skills, "stat": stats, "hook": hooks}.get(kind, set()).__contains__(rest)


def modifiers(skill, stat, at99, tier):
    (lo, hi), (flo, fhi) = TIERS[tier]
    return [
        {"attribute": f"{PREFIX}level.{skill}", "operation": "add_value", "value": {"min": lo, "max": hi}},
        {"attribute": f"{PREFIX}stat.{stat}", "operation": "add_value",
         "value": {"min": max(0.01, round(at99 * flo, 2)), "max": max(0.01, round(at99 * fhi, 2))}},
    ]


def skill_attributes(template):
    """Every exile_core:skill_* attribute an elite or invader names, wherever its stats block keeps them."""
    out, stack = [], [template.get("stats")]
    while stack:
        node = stack.pop()
        if isinstance(node, dict):
            a = node.get("attribute")
            if isinstance(a, str) and a.startswith(PREFIX):
                out.append(a)
            stack.extend(node.values())
        elif isinstance(node, list):
            stack.extend(node)
    return out


def main(check):
    skills, stats, hooks = registry()
    problems, stale = [], []
    files = {p.relative_to(INVADERS).with_suffix("").as_posix(): p for p in sorted(INVADERS.glob("*/*.json"))}
    for name in sorted(set(ARCHETYPES) - set(files)):
        problems.append(f"no invader file for {name}")
    for name in sorted(set(files) - set(ARCHETYPES)):
        problems.append(f"invader {name} has no archetype here")
    for name, (skill, stat) in ARCHETYPES.items():
        if skill not in skills:
            problems.append(f"{name}: unknown skill {skill}")
        if stat not in stats:
            problems.append(f"{name}: unknown stat {stat}")
    if problems:
        print("\n".join(problems))
        return 1

    for name, path in files.items():
        skill, stat = ARCHETYPES[name]
        text = path.read_text(encoding="utf-8")
        data = json.loads(text)
        for tier, block in data["stats"].items():
            if tier not in TIERS:
                problems.append(f"{name}: rarity {tier} has no row in TIERS")
                continue
            kept = [m for m in block.get("attribute_modifiers", []) if not m["attribute"].startswith(PREFIX)]
            block["attribute_modifiers"] = kept + modifiers(skill, stat, stats[stat], tier)
        want = json.dumps(data, indent=2) + "\n"
        if want != text:
            stale.append(path)
            if not check:
                path.write_text(want, encoding="utf-8")

    templates = sorted(ELITES.glob("*.json")) + sorted(INVADERS.glob("*/*.json"))
    read = mob_read(stats)
    read_skills = {s.split(".", 1)[0] for s in read}
    named = 0
    for path in templates:
        for a in skill_attributes(json.loads(path.read_text(encoding="utf-8"))):
            named += 1
            kind, _, rest = a[len(PREFIX):].partition(".")
            where = path.relative_to(ROOT)
            if not known(a, skills, stats, hooks):
                problems.append(f"{where}: unknown attribute {a}")
            elif kind == "stat" and rest not in read:
                problems.append(f"{where}: {a} is read only for players, so it does nothing on a mob")
            elif kind == "level" and rest not in read_skills:
                problems.append(f"{where}: {a} has no stat a mob reads, so it does nothing on a mob")
            elif kind == "hook":
                problems.append(f"{where}: {a} is a player's hook (stamina, XP, wielding), not a mob's")
    if problems:
        print("\n".join(problems))
        return 1
    if check and stale:
        for p in stale:
            print(f"stale: {p.relative_to(ROOT)}")
        return 1
    print(f"{len(files)} invaders with skill modifiers, {named} skill attributes across {len(templates)} templates known"
          + (f", {len(stale)} files written" if stale and not check else ""))
    return 0


if __name__ == "__main__":
    sys.exit(main("--check" in sys.argv))
