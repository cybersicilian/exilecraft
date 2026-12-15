# Boss trials: test a fight in survival and log how hard it was

An operator tool (Ian, 2026-12-03): set a character up with any gear, skills and perks, make it unable to die, fight
a boss in survival, and get a JSON record of the fight to hand to an assistant for balancing. The code is
`mods/exile-core/.../trial/` (mod-neutral; the screen in `trial/client/`, its wire in `TrialNet`) plus a few hooks in
Frontier's `FrontierBoss` and `BossFinisher`.

## The loop

`/exile trial` opens the **trial screen** (operators). Everything is a click there; the same switches stay as commands
for scripts (below).

1. Turn on **Immortal** and **Record** (the switches at the top of every tab). The first change to your character keeps
   its skills, perks and inventory on disk; **Restore my character** (Loadouts) puts them back.
2. Set the character up:
   - **Skills**: every skill with a level stepper (shift: ten at a time), its perks taken of those its level allows, and
     **all** to take them; "Every skill to" 1/10/25/50/75/99; the attribute picks.
   - **Perks**: every perk, searchable, filtered by taken, within level or capstone; a click takes or drops one.
   - **Gear**: your inventory beside every item in the game (searchable, filtered by weapons, armour, tools, food and
     potions). Click an item, then the slots it goes in (shift: a full stack); shift-click an item to put it straight
     in (armour on); click a filled slot to copy it; right-click a slot to empty it.
   - **Loadouts**: name the build and save it; click a saved one to load it; save over or delete (each asks twice).
3. Call the boss with `/exile boss <id>` (below), or summon or walk to it, and fight it. The record opens on its reveal, or on the first blow traded with it
   (`/exile trial watch <entity>` records anything, a Warden or a mini-boss, from now).
4. When the boss dies (or you leave it for a minute, or press **Stop and write**) the fight is written and chat shows
   your numbers with **[Copy summary]** and **[Copy path]**. **Heal** makes you whole between attempts.
5. **Fights** lists the recorded fights, newest first (when, boss, outcome, time, boss DPS, damage taken, deaths averted,
   closest call); pick one to see each blow's landed, hit rate, damage per hit, lethal and tell. **Copy summary**,
   **Copy path**, or **Copy all shown** (every fight the search keeps, as JSON lines) to hand to an assistant with what
   you felt.
6. Turn the switches off and restore your character.

The commands, for scripts or a client without the screen: `/exile trial status`, `on`, `off`, `immortal <bool>`,
`record <bool>`, `heal`, `watch <entity>`, `stop`, `skill <skill|all> <level>`, `perk <id>`, `perks <skill|all>`,
`attribute <vitality|stamina|focus> <points>`, `loadout [save|load <name>]`, `restore`.

## Calling a boss by command (#2695)

`/exile boss` (operators) lists every boss that can be called, each a click. `/exile boss <id>` calls it where you
stand, the way its summon item does (its reveal, its target, its arena); `/exile boss <id> trial` turns Immortal and
Record on first; `/exile boss clear` sends away every boss called so and clears the storms brought for them.

The sky a summon checks is brought, then held every second while the boss lives: night is the caller's own local
night (the clock runs forward to the sun's lowest over you), and a thunderstorm is summoned over the arena, so the
Gale Orrery doesn't flee a drifting storm and the Tolling Ring doesn't fade at dawn. What the sky can't fix is checked
and named instead:

| id | Brought and held | Checked |
| --- | --- | --- |
| `tolling_ring` | night | open sky |
| `ooze_regent` | | a slime island's gel pool within 24 blocks (12 blocks of island round it) |
| `splinter_matriarch` | | set down 10 blocks ahead (no summon yet) |
| `thrummother` | | set down 8 ahead, arena on you (no comb needed) |
| `mossback_engine` | | set down 10 ahead, arena on you (no shrine needed) |
| `mossback_engine_starborn` | | as `mossback_engine`, in its returned form (#3380); the Seal is not asked |
| `foundry_keeper` | night | set down 8 ahead, arena on you |
| `slag_regent` | | the Nether |
| `gale_orrery` | thunderstorm | the overworld; the lightning rod beside you is its centre, else you |
| `vohr_ym_terat` | night | the overworld, open sky |
| `selenarch` | | open sky |
| `kaplan` | | woken in his keep, within 256 blocks |

One of a kind within 128 blocks and the call is refused, as the summon items refuse. The rod's height and summit test
are not asked: the command is for testing the fight, not the climb. Bosses register through Exile Core's
`trial/BossCalls` (mod-neutral); Frontier's are in `boss/BossCallTable.java`.

Immortality changes only death: a hit that would kill you is cancelled, counted as a **death averted**, and you stand
up whole (every part healed, fire and harmful effects gone; out of the world puts you back by the boss). Limb damage,
hunger, knockback and the bosses' finishers all stay real. `/kill` still kills.

## Where the files are

Under the game (or server) directory, `exile-trials/`:

| Path | What |
| --- | --- |
| `fights/<yyyyMMdd-HHmmss>-<boss>.json` | One fight, whole |
| `fights/index.jsonl` | One summary line per fight, for comparing many |
| `loadouts/<name>.json` | Loadouts, written by `save` or by hand / by an assistant |
| `backups/<player uuid>.dat` | Your character before its first trial change (NBT) |

## A fight file

Compact JSON, self-describing (`about` explains the fields). Top level, in order:

- `schema` (`exile.fight/1`), `about`, `started`.
- `summary`: `outcome` (`boss_killed`, `stopped`, `abandoned`, `boss_gone`, `timeout`, `server_stopped`),
  `duration_s`, `combat_s` (from the first blow traded), `boss_dps`, `damage_to_boss`, `boss_healed` (leash and
  regeneration), `damage_to_adds`, `damage_taken`, `hits_taken`, `hits_absorbed` (took nothing: shields, armour,
  invulnerability frames), `deaths_averted`, `deaths`, `falls_per_10_min`, `closest_call_vital`, `time_low_s` (vital
  at or under 25%), `biggest_hit`, and:
  - `attacks`: one row per named blow, `Class.method` of the code that wound it up: `started`, `landed`, `hit`,
    `hit_rate` (instances that hurt anyone over instances that landed), `player_hits`, `damage`, `damage_per_hit`,
    `lethal`, `tell_s` (mean wind-up), `blows` (a pummel's jabs are one instance, several blows).
  - `causes`: every damage source, the named blows plus everything else (`entity/damage_type`, `env/...` for none):
    `hits`, `damage`, `share`, `lethal`.
  - `phases`: `from_s`, `duration_s`, `dealt`, `taken`, `falls`, `boss_dps` per phase.
  - `notes`: counted beats (`reveal`, `finisher.mark`, `finisher.seize`, `finisher.kill`, `finisher.broken`,
    `finisher.escaped`).
  - `context`: the boss's Resonance mode, phase at the start, the director's tell cap, and its `form`: `base`, or
    `starborn` for a beaten boss that has returned after the Seal (#3380). The returned form is recorded under its
    own name ("The Starborn Mossback Engine"), and the Fights tab's two form filters keep one form or the other.
- `boss`: `at_start` and `at_end` (type, name, health, max health after group scaling, armour, attack, speed).
- `players`: each fighter's `stats` (`dealt`, `taken`, `hits`, `deaths_averted`, `falls_by_cause`,
  `health_lost_by_part`, `closest_call_vital`, ...) and the `loadout` they joined in (skills, perks, attributes, feats,
  items with their full components, and `stats`: max health, armour, toughness, attack damage and speed, movement
  speed, each part's max).
- `events`: in order, each with `t` (seconds) and `phase`: `open`, `join`, `attack` (a wind-up: `attack`, `tell`),
  `hit` (`p`, `attack` if a named blow, `cause`, `source` damage type, `by` entity, `raw`, `taken`, `hp` and `vital`
  after, `parts` lost, `dist`, `lethal`), `dealt` (`target` `boss` or an add's type, `with`, `amount`, `boss_hp`),
  `averted`, `death`, `phase` (`to`), `note`.
- `samples`: once a second per fighter, `[t, player, hp, vital, dist, boss_hp, phase]`.

Blows spawned by a landing blow (a glob, a jet, a storm) are stamped with it, so their hits count for the blow that
made them. A boss outside Frontier (anything in `#c:bosses`, or recognised by `FightLog.recognise`) is recorded
without blow names: its hits are put down to their cause.

## Ordinary fights

While you record, the fights you trade blows in with anything that isn't a boss are tallied too (#2477,
`trial/MobTally`): one file per server session in `exile-trials/mobs/`, rewritten every five minutes and at shutdown.
Each row is one creature kind at one level against your act (the act band of the combat skill in your hand): kills,
your hits and damage, hits per kill, seconds per kill, its hits on you and their mean share of your max health, and
your deaths to it (an averted death counts).

`python3 tools/progression/mob_budgets.py <server dir>` reads them, sums per creature and act, and says which role
windows of `docs/progression/balance/budgets.json` each on-band creature falls in (Act 0's windows grown by
`rise_per_act` per act), flagging one outside every role or whose hit is over its role's cap.

## A loadout file

Hand-written or saved; every key optional. Loading replaces skills, perks, attribute picks, the inventory and (if
given) feats; anything unknown is listed back as left out.

```json
{
  "name": "act4-sentinel",
  "note": "What a careful Act 4 player brings to the Foundry Keeper",
  "skills": {"warrior": 35, "sentinel": 30, "smithing": 25},
  "perks": ["warrior.<node>", "sentinel.<node>"],
  "attributes": {"vitality": 4, "stamina": 2},
  "items": [
    {"slot": "hotbar.0", "item": {"id": "minecraft:iron_sword", "count": 1}},
    {"slot": "hotbar.1", "item": {"id": "minecraft:cooked_beef", "count": 16}},
    {"slot": "chest", "item": {"id": "minecraft:iron_chestplate", "count": 1}},
    {"slot": "offhand", "item": {"id": "minecraft:shield", "count": 1}},
    {"slot": "curios.ammo.0", "item": {"id": "minecraft:arrow", "count": 64}}
  ]
}
```

Slots: `hotbar.0` to `hotbar.8`, `pack.9` to `pack.35`, `head`, `chest`, `legs`, `feet`, `offhand`, and the
accessory slots as `curios.<kind>.<n>` (`curios.curio.0` the accessory pool, `curios.ammo.2`; kinds are Curios' slot
ids). Accessories are saved, loaded, kept in the trial backup and listed in a fight's `loadout.items` like the rest
(#2076); one that can't be worn there, or a slot not open (an ammo slot past the loadout's perks), is listed back as
left out. Items are
vanilla's item codec (`id`, `count`, `components`), so Tinkers tools and prefabs keep their materials: save one from
the game to see its form. Perk ids autocomplete in `/exile trial perk`.

## Limits

- The screen's words are plain English literals (an operator tool), not lang keys.
- Not yet played: [#2077](https://github.com/cybersicilian/exilecraft/issues/2077) is the first recorded fight.
- Blow names come from the code (`FoundryKeeperEntity.startClap`): readable to an assistant with the repo, terse
  without it.
- Health taken is read from the body a tick after the hit, so a heal in the same tick hides that much of it.
