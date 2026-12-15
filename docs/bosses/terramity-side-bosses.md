# Terramity's side bosses: Gob and the Trial Guardian (#668, #3264)

Two fights came in with the trimmed Terramity port (`mods/terramity`, slices S4 and S5). Both are optional side
bosses: off the main ladder, no tier core, never a gate (`mods/terramity/FORK.md` § "Decisions for the bosses"). This
file holds each to the bar in [BRIEF.md](BRIEF.md). The moves, numbers and timelines are not repeated here: they are
in the port's specs, read from the 0.9.8 classes (`mods/terramity/specs/gnomes.md` § 3,
`mods/terramity/specs/trial-spire.md` § 2), and the port keeps every one of them with the fixes FORK.md lists.

Written 2026-12-13 from the specs and the ported classes. The port is unbooted, so every number below is the mod's
own and untuned.

## Shared rules for both

- **Rule 1 (ours, not borrowed) and rule 7 (vanilla-style models) have one standing exception:** these are Aurukel's
  fights and GeckoLib models, ported with permission (FORK.md). Everything else in the brief applies.
- **Band.** Gob fights at Act 3 (level band 200-280) and the Guardian at Act 5 (360-450). Exile Core's level scaling
  sets damage and health on top of the mod's base numbers; the base numbers are tuned at the #632 boot toward the
  brief's lengths (Acts 1-4: 2 to 3 minutes; Acts 5-9: 3 to 5 minutes).
- **Scaling.** The port keeps the mod's own multiplayer health scaling (1 + 0.667 per player past the first, with its
  off-by-one). The brief's is 1 + 0.75 × (players − 1). One of the two has to go at the boot: see Open questions.
- **Drops (rule 9).** A fixed count of beads named in the table (Ian, 2026-12-13; #3487), a trophy part of the boss's own Tinkers material with one trait
  (`tools/progression/trophies.py`: one part for each fighter within 48 blocks whose most-trained archetype it is,
  every kill), and nothing else of theirs: every gear, curio and music-sheet drop is cut.
- **No arena lock.** Neither fight seals a room. Both despawn when the last player near them dies.

## Gob, King of Gnomes (Act 3)

- **Who it is.** The gnomes' king: 2.2 times a gnome's size, a yellow twelve-notch bar, 450 health before scaling.
  Epithet: none yet (see Open questions).
- **Summon and arena.** A cave gnome sells its red hat for a diamond. Offering the hat at the Golden Gnome Statue in
  a Court of Gnomes calls Gob. The court is his arena: an open hall, no leash.
- **Attacks.** Six, picked evenly every 60 to 110 ticks, each with its own animation as its tell: a thrown
  projectile, a spin, a jump, a point that calls royal gnomes, a punch and a slam whose shockwave lifts blocks. Below
  10 health he only swings. No phases.
- **Adds.** Royal gnomes, at most 8 standing near him (the port's cap).
- **Fairness against the brief.** Every attack has a wind-up of at least a second (the animations run 2.0 to 2.7 s),
  which meets "every attack is told". Fixed in the port: the shockwave honours mobGriefing and skips block entities
  and unbreakable blocks; melee reach is vanilla's; Gob owns his fangs. Not yet held to the brief: no grace window
  after a hit, no cap on a single hit as a share of health, and one phase where Acts 1-4 allow two.
- **Drops.** Gold (4 to 7), 3 to 5 topaz beads (untuned; as built in `terramity/loot_table/entities/gob.json`), and the trophy: a **broad blade of Gnome King's
  Gold**, trait **Magnetic** (it draws the drops in: the hoarder's role).
- **Verdict.** (a) Keep the mod's fight and change only data. It is a short optional fight a party meets once.

## The Trial Guardian (Act 5)

- **Who it is.** The keeper at the top of a Trial Spire: 800 health before scaling, a white twelve-notch bar, immune
  to arrows, fire, falls and blasts, so it is fought at arm's length or with spells.
- **Summon and arena.** A spire key (spire chests, or the last Guardian) opens the spire's keyholes and then the
  Guardian's Padlock at the top, which wakes it. A padlock calls no second Guardian while one stands within 48
  blocks. The top room is the arena; stygian blood pools in it.
- **Attacks.** Six, picked evenly: a swept laser (8.8 s), a charged blast (36 damage and Hexed, 42 in phase 2), a
  teleport slam onto the nearest player, effigies called up, a breath, and a clap that sends stygian souls after
  players. **Phase 2** at half health: a scream, a tremor, and every soul lamp in the spire turns to an omen lamp.
- **Adds.** Dungeon effigies and stygian souls (souls hunt players only, and burst on touch).
- **Fairness against the brief.** Tells are long (2.4 to 8.8 s). Fixed in the port: the Guardian faces its target
  level, Hexed lands once (half a player's health) where upstream re-applied it, the blast honours mobGriefing. Not
  yet held to the brief: Hexed's half of current health and the 36-damage soul touch can chain past the 35% cap on
  one hit, there is no grace window, and arrows doing nothing is a hard counter to the ranged archetype, which the
  brief's "every archetype can fight" asks us to soften or say plainly at the door.
- **Drops.** A spire key (so the fight can be repeated), 8 to 12 topaz beads (untuned; as built in `terramity/loot_table/entities/trial_guardian.json`), and the trophy:
  a **focus crystal of the Guardian's Eye**, trait **Unstable**, taking the blood school. Its hand is cut.
- **Verdict.** (a) Keep the mod's fight and change only data, with one change owed at the boot: the Hexed and
  soul-touch chain capped to the brief's 35%.

## Open questions

- **Health scaling:** the mod's 1 + 0.667 per extra player, or the brief's 1 + 0.75 × (players − 1)? Recommended:
  the brief's, so every boss in the pack scales the same way.
- **Arrow immunity on the Guardian:** keep it (and say so on the padlock's hint), or let arrows do half? Recommended:
  keep it and say so; the spire is a melee and magic trial.
- **Epithets:** neither has a row in [epithets.md](epithets.md). Suggested: Gob, *the Hoard King*; the Trial
  Guardian, *the Sealed Warden*.
- **Trophy traits:** Magnetic and Unstable are agent defaults (DESIGN-CALLS § "Terramity wiring (#3264"); Unstable is
  also the Echo of the Chord's.
