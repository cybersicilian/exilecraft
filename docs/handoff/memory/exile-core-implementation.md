---
name: exile-core-implementation
description: Exile Core implementation slices (Nov 2026): merged state, where state lives, build route, pending rework
metadata:
  type: project
  modified: 2026-11-29T04:40:00.000Z
---

2026-11-28: all six Exile Core slices are merged into user/Ian (#77 skills, #78 Jev, #82 body, #83 roster wiring, #85 food and Cook's Table, #87 alchemy cauldron). The integrated head built and server-started clean on Ian's Mac. Follow-ups: #79, #80, #81, #84, #86. The congruency audit (branch claude/core-congruency) is not merged yet.

- One store per concept: skill progress, every boost (dish/flask) and every first live in exile-rules `Progress` (PlayerData.progress()). Read via `ExileSkills`, write XP only via `ExileXp.award/awardFirst/grantLevel`.
- Pending rework to the third skills draft (Skills and perks tab): 21 skills in 3 areas of 7, a free root, verb perks, a feat every 10th level, no temporary skill boosts. Ian (2026-11-28) KEEPS the Vitality/Stamina/Focus attribute pick each level, so keep Attribute.
- Perks and flat bonuses are data: data/exile_core/exile/skills/<skill>.json. Flat bonuses applied in code: skills/SkillEffects.
- UI (Ian, 2026-11-28): skeuomorphic in-world first, but menus are OK when there's a reason (no longer a hard ban).
- Character level has NO cap (Ian, 2026-11-29; PR #237): every skill at 99 = level 124, Legendary resets keep it climbing; skills still stop at 99.
- Cauldrons (Ian, 2026-11-29): one family, no duplicates. exile_core:clay_cauldron (Act 0, campfire, water only, inner 6.5 of the water map) and exile_core:cauldron ("Cauldron", iron; was alchemist_cauldron, aliased). Vanilla and Iron's alchemist cauldrons are hidden; vanilla ones convert on use or place. Merged in PR #194.
- Build route: a Remote Control session on Ian's Mac builds in worktrees under ~/Documents/Projects/fg27-build/ (server port 25599). Cloud can run libs/exile-rules tests only.

Related: [[friendsgiving-mc-27]]
