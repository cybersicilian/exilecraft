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

- One attribute per skill (`exile_core:skill_level.<skill>`, `skills/SkillLevels.java`), 232 direct stat attributes (`exile_core:skill_stat.<skill>.<stat>`, `skills/SkillStats.java`), and 7 system hook attributes (`exile_core:skill_hook.<hook>`, `skills/SkillStats.java`), all attached to every `LivingEntity` (players, mounts, mobs, and Apothic elites).
- Anything that grants attributes grants levels, stats, or hooks with no glue code of its own: Apotheosis affixes and gems, Curios, Tinkers modifiers, and an item's own attribute modifiers (Rhev Boul's knacks).
- `ExileSkills.bonus` combines a player's trained skill bonus (`FlatBonus.scale` with bonus levels) plus any `exile_core:skill_stat.<skill>.<stat>` modifier; mobs evaluate bonus levels plus `skill_stat`. All attributes are registered at start-up from `data/exile_core/exile/skills/`.

## Where the affixes come from

| Source | Scope | Values |
| --- | --- | --- |
| **Skill-level affixes** (`data/exile_tinkers/affixes/skill_level/`, written by `tools/skills/skill_affixes.py`) | 112 skills: 31 core (including Chemistry; Gunnery & Gunsmithing include `apotheosis:bow`), 12 superskills, and 69 practical odd skills | common 1, uncommon 1-2, rare 2-3, epic 3-5, mythic 4-8 |
| **Skill-stat affixes** (`data/exile_tinkers/affixes/skill_stat/`) | 105 live non-pending skill bonuses (core, super, and practical odd stats) | ~4–6% (common) to ~22–30% (mythic) of `at99` (or +1 to +9 for count stats) |
| **System-hook affixes** (`data/exile_tinkers/affixes/skill_hook/`) | 7 hooks: `stamina_on_hit`, `stamina_on_block`, `stamina_on_kill`, `adrenaline_rate`, `skill_xp_gain`, `wield_ease`, `reach_ease` | Stamina 1–25, XP/Adrenaline 3%–30%, Ease 1–12 |
| **Rhev Boul's knacks** ([emporium.md](../emporium.md)) | Any skill with an attribute, niche ones included: +4 Hugging on a fish | 1-5, on 30% of his lots |

The split stays deliberate: affixes cover practical skills, stats, and hooks on the gear that does each job, while Rhev still carries the eccentric oddities.

## Defaults taken

- Bonus levels feed the flat bonus only (not perks or gates): the request was about the scaling passives.
- +50 in a skill at most from all gear, so the curve past 99 stays readable.
- Affix weights scale by tier (`core` 8, `super` 5, `odd` 4, `skill_stat` 5, `skill_hook` 8) so the enlarged pool does not crowd out combat affixes.

## Checks

- `python3 tools/skills/skill_affixes.py --check`: the 224 affix files and their names are current.
- `ProgressTest` (FlatBonus past 99), `EmporiumRulesTest` (knacks in bounds, priced).
- Not yet compiled or booted in client: the tooltip lines, rolled affixes, and entity-wide hooks.
