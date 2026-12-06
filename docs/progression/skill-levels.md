# Bonus skill levels from gear

Ian, 2026-12-05: "Let's extend the apothic modifiers to actually give flat level bonuses to skills as well (which can go
above 99 to increase the scaling passive bonuses.) This can also be used to supplement Rhev Boul's content layer."

## What it does

- Gear can carry **+N levels in a skill**. The tooltip line reads "+3 Mining".
- Bonus levels raise **only the skill's flat bonus** (its passives, [passives.md](passives.md)), and they carry on past 99:
  the figure at 99 grows by the same step per level, so Mining 99 with +20 is about 1.2 times the 99 figure
  (`FlatBonus.scale(level, bonus)`). Trained levels still stop at 99.
- They never count for perks, level gates, XP, the level-up draft or the character level. Those read the trained level.
- All sources stack, up to **+50** in a skill (`SkillLevels.MOST`). Caps that already hold still hold: no sum of harm,
  stamina or wear bonuses takes off more than 90% (`Passives.MOST`).

## How it works

One attribute per skill, `exile_core:skill_level.<skill>`, on every player (`skills/SkillLevels.java`). Anything that
grants attributes grants levels, with no code of its own: Apotheosis affixes and gems, Curios, Tinkers modifiers, an
item's own attribute modifiers. `ExileSkills.bonus` (and Agility's stamina discount) add the player's value to the
trained level. The attributes are registered at start-up for every skill file in Exile Core's jar
(`data/exile_core/exile/skills/`, 163 skills), so a new niche skill there gets one with no code; a skill only a datapack
adds has none.

## Where the levels come from

| Source | Skills | Levels |
| --- | --- | --- |
| **Apotheosis affixes** (`data/exile_tinkers/affixes/skill_level/`, written by `tools/skills/skill_affixes.py`) | The 30 core skills, each on the gear that does its work: Mining and Logging on breakers, Warrior on melee weapons and chestplates, Archery on bows, Sentinel on shields, Agility on boots and leggings, the crafts and trade on accessories | common 1, uncommon 1-2, rare 2-3, epic 3-5, mythic 4-8 |
| **Rhev Boul's knacks** ([emporium.md](../emporium.md)) | Any skill with an attribute, niche ones included: +4 Hugging on a fish | 1-5, on 30% of his lots |

The split is deliberate: affixes are the steady road for the skills everyone trains; Rhev is where the odd skills come
from, so a Hat of +3 Getting Ambushed is something you find, not something you farm.

## Defaults taken

- Bonus levels feed the flat bonus only (not perks or gates): the request was about the scaling passives.
- +50 in a skill at most from all gear, so the curve past 99 stays readable.
- Affix weight 10 each (Apotheosis' own stat affixes are 20-25), so thirty of them don't crowd out the rest.

## Checks

- `python3 tools/skills/skill_affixes.py --check`: the affix files and their names are current.
- `ProgressTest` (FlatBonus past 99), `EmporiumRulesTest` (knacks in bounds, priced).
- Not yet seen in a client: the tooltip line, an affix rolling on a find, a knack lot in Rhev's window.
