#!/usr/bin/env python3
"""Apotheosis affixes that give bonus skill levels (Ian, 2026-12-05), one per core skill, and their names.

Each affix is an ordinary "apotheosis:attribute" affix on Exile Core's per-skill attribute
exile_core:skill_level.<skill> (skills/SkillLevels.java), so it rolls, reforges and shows like any other. Bonus levels
feed the skill's flat bonus only, and carry it past 99 (FlatBonus.scale). The 30 core skills roll on gear whose job
they are; the niche skills come only from Rhev Boul's knacks (docs/emporium.md), so the odd ones stay odd.

    python3 tools/skills/skill_affixes.py           # writes the affix files and the lang lines
    python3 tools/skills/skill_affixes.py --check   # fails if either would change
"""

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
AFFIXES = ROOT / "mods/exile-tinkers/src/main/resources/data/exile_tinkers/affixes/skill_level"
LANG = ROOT / "mods/exile-tinkers/src/main/resources/assets/exile_tinkers/lang/en_us.json"

ACC = "exile_tinkers:accessory"
A = "apotheosis:"
# skill: (gear it rolls on, prefix name, suffix name). One job per row: the gear that does the skill's work.
SKILLS = {
    "mining": ([A + "breaker"], "Prospector's", "of the Deep Seam"),
    "logging": ([A + "breaker"], "Woodsman's", "of the Felled Oak"),
    "farming": ([A + "breaker", ACC], "Harvester's", "of the Long Furrow"),
    "husbandry": ([A + "shears", ACC], "Herder's", "of the Fold"),
    "foraging": ([A + "helmet", ACC], "Gatherer's", "of the Hedgerow"),
    "hunting": ([A + "bow", A + "melee_weapon"], "Stalker's", "of the Chase"),
    "fishing": ([A + "trident", ACC], "Angler's", "of the Still Pond"),
    "exploration": ([A + "boots", A + "helmet", ACC], "Wayfarer's", "of Far Roads"),
    "trade": ([ACC], "Haggler's", "of the Open Market"),
    "agility": ([A + "boots", A + "leggings"], "Nimble", "of the Cat"),
    "smithing": ([ACC], "Smith's", "of the Anvil"),
    "gunsmithing": ([ACC], "Gunwright's", "of the Rifled Bore"),
    "engineering": ([ACC], "Engineer's", "of the Gear Train"),
    "arcana": ([A + "helmet", ACC], "Arcanist's", "of Hidden Lore"),
    "enchanting": ([ACC], "Enchanter's", "of the Bound Word"),
    "alchemy": ([ACC], "Alchemist's", "of the Alembic"),
    "cooking": ([ACC], "Cook's", "of the Hearth"),
    "construction": ([ACC], "Builder's", "of the Plumb Line"),
    "tailoring": ([A + "shears", ACC], "Tailor's", "of the Fine Stitch"),
    "gemcutting": ([ACC], "Lapidary's", "of the Facet"),
    "warrior": ([A + "melee_weapon", A + "chestplate"], "Warrior's", "of the Line"),
    "sentinel": ([A + "shield", A + "chestplate", A + "leggings"], "Bulwark", "of the Wall"),
    "archery": ([A + "bow", A + "helmet"], "Fletcher's", "of the True Shot"),
    "gunnery": ([A + "helmet", ACC], "Gunner's", "of the Steady Aim"),
    "channeling": ([A + "helmet", ACC], "Channeler's", "of the Current"),
    "warding": ([A + "chestplate", ACC], "Warded", "of the Circle"),
    "summoning": ([ACC], "Summoner's", "of the Called"),
    "performance": ([ACC], "Showman's", "of the Encore"),
    "throwing": ([A + "trident", A + "melee_weapon"], "Thrower's", "of the Long Arc"),
    "siegecraft": ([ACC], "Sapper's", "of the Breach"),
}
# Bonus levels by rarity: a mythic find is worth most of a year's training, never a whole skill.
VALUES = {
    "common": (1, 1), "uncommon": (1, 2), "rare": (2, 3), "epic": (3, 5), "mythic": (4, 8),
}
WEIGHT = 10


def affix(skill):
    cats = SKILLS[skill][0]
    return {
        "type": "apotheosis:attribute",
        "attribute": f"exile_core:skill_level.{skill}",
        "categories": cats,
        "definition": {"affix_type": "stat", "exclusive_set": [], "weights": {"quality": 0.1, "weight": WEIGHT}},
        "operation": "add_value",
        "values": {A + r: {"min": lo, "max": hi, "step": 1} for r, (lo, hi) in VALUES.items()},
    }


def lang_lines():
    out = {}
    for skill, (_, prefix, suffix) in SKILLS.items():
        key = f"affix.exile_tinkers:skill_level/{skill}"
        out[key] = prefix
        out[key + ".suffix"] = suffix
    return out


def main(check):
    stale = []
    want = {AFFIXES / f"{s}.json": json.dumps(affix(s), indent=2) + "\n" for s in SKILLS}
    for path, text in want.items():
        if not path.exists() or path.read_text(encoding="utf-8") != text:
            stale.append(path)
            if not check:
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(text, encoding="utf-8")
    for extra in AFFIXES.glob("*.json") if AFFIXES.exists() else []:
        if extra not in want:
            stale.append(extra)
            if not check:
                extra.unlink()
    lang = json.loads(LANG.read_text(encoding="utf-8"))
    missing = {k: v for k, v in lang_lines().items() if lang.get(k) != v}
    if missing:
        stale.append(LANG)
        if not check:
            # Appends before the closing brace so the rest of the file keeps its own layout.
            text = LANG.read_text(encoding="utf-8").rstrip()
            assert text.endswith("}")
            body = text[:-1].rstrip()
            lines = [k for k in missing if k not in lang]
            for k in missing:
                if k in lang:
                    raise SystemExit(f"{LANG}: {k} differs; fix it by hand")
            add = ",\n".join(f"  {json.dumps(k)}: {json.dumps(missing[k], ensure_ascii=False)}" for k in lines)
            LANG.write_text(body + ",\n" + add + "\n}\n", encoding="utf-8")
    if check and stale:
        for p in stale:
            print(f"stale: {p.relative_to(ROOT)}")
        return 1
    print(f"{len(SKILLS)} skill-level affixes" + (" up to date" if not stale else f", {len(stale)} files written"))
    return 0


if __name__ == "__main__":
    sys.exit(main("--check" in sys.argv))
