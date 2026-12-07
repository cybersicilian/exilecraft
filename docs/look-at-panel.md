# The look-at panel

Jade's look-at panel shows what your character knows about the block or creature in front of them. Ian, 2026-12-03:
"Let's reflavor Jade to show information with the proper informational skill (or Creative mode). Some information
should always show, with question marks in place of what's known. Perhaps there should even be an Observer skill?" and
"this mechanism should be re-aestheticized to match with the rest of the game." It replaces the 2026-11-29 call "Keep
Jade on" (DESIGN-CALLS.md, under UI), which kept the panel as an out-of-character readout.

## What shows

- **Always:** the name and icon of what you look at, the break bar, and the lines Exile Core and a few container mods
  add (frames, stands, drawers, framed blocks, graves, lecterns and the like). Nobody needs a skill to see that a chest
  is a chest.
- **A creature's level** (#2475, `compat/jade/MobLevelJade`): skull pips under its name against the level of the
  combat skill you hold (`CombatEvents.heldSkill`), by act band (`LevelGap`): one grey below your band, one white on
  it, two yellow a band above, three red two or more, then the level as a small figure. Nothing for a creature no
  level band names.
- **Creative and Spectator:** every line, including the mod's name, which Survival never shows (Ian's card).
- **A skill line:** read when any one skill listed for it is at its level. Health is read by Hunting, Husbandry,
  Warrior, Archery or Sentinel at 10; a crop's growth by Farming or Gardening at 5 or Foraging at 10; a furnace's fuel
  and progress by Cooking or Smithing at 5; a machine mod's lines by Engineering at 10 or 20.
- **Everything else:** Observation reads it. Observation is listed on every line as the second road, at a higher level
  than the trade skills (20 for plain lines, 45 for workings, 70 for machines and magic), and reads the lines nobody
  else claims from level 5. At 99 it reads every skill line.
- **An unread line** keeps its icon and shows a muted ? and, on the right, the icon of the first skill that reads it,
  so the player knows which skill to train (Ian's card: "Icon, ?, skill icon").

Observation's bonus takes up to 30% off every level a line needs (at 99): Engineering 20 becomes 14.

## Observation

Odd-jobs skill, importance 4 (docs/progression/skills-niche-observation.md). The first look at each kind of block or
creature pays 20 XP, up to 1,024 kinds, which is about level 33. Its perks (Field Notes, Tells, Weak Spot, Appraiser,
Long Look) and a second XP source for the climb past 33 are open work ([#2143](https://github.com/cybersicilian/exilecraft/issues/2143)).

## The look

The panel draws in the Dusk look the Ledger and the HUD use: the Dusk sheet as its box, gilt for the name, cream text,
muted notes, the Dusk slot behind the icon, no text shadow. The theme is `exile_core:dusk`
(`assets/exile_core/jade_themes/dusk.json`), picked in `pack/config/jade/jade.json`.

## How it works

- **The table:** `mods/exile-core/src/main/resources/assets/exile_core/look_at.json`. A line is named by its Jade
  provider's uid (`minecraft:entity_health`), a whole mod by `<namespace>:*`, the rest by `*`; the most exact entry
  wins. `always` and `creative` list lines no skill reads. Both sides read it from the jar, so a resource pack can't
  change who reads what.
- **The rules:** `libs/exile-rules/.../LookAtRules.java` (pure, tested in `LookAtRulesTest`) matches uids to lines and
  works out which lines a player reads from a skill-level function and the ease.
- **The server** (`compat/jade/LookAtJade.java`) sends, with each look, a bit per table line the looker reads, and
  credits Observation for a first look. Skills never go to the client.
- **The client** (`compat/jade/LookAtMask.java`) runs last on every tooltip: it replaces each unread line with icon, ?
  and skill icon, and removes Creative-only lines.

The sneak-look slip over a working block (docs/diegetic-tells.md, layer 4) reads by the same table: its lines are
`exile_core:slip_heat`, `exile_core:slip_time` and `exile_core:slip_fuel`, and `LookAtTable.known` is shared.

## Adding a line

A new mod's lines fall under `*` (Observation 5) until the table names them. Give a mod's namespace a row when one skill
plainly owns what it shows (`"line": "ae2:*", "read": ["engineering 20", "observation 70"]`), or name a single provider
uid for a finer split. List Observation last, at 20, 45 or 70 by how deep the line reads. Give the line an `icon`
(`item:<id>` or `sprite:<id>`) when its own icon would vanish with the masked text. A skill id that doesn't exist logs
a warning at the first look.
