# Boss trials: test a fight in survival and log how hard it was

An operator tool (Ian, 2026-12-03): set a character up with any gear, skills and perks, make it unable to die, fight
a boss in survival, and get a JSON record of the fight to hand to an assistant for balancing. The code is
`mods/exile-core/.../trial/` (mod-neutral) plus a few hooks in Frontier's `FrontierBoss` and `BossFinisher`.

## The loop

1. `/exile trial on`: immortal and recording. (Your character's skills, perks and inventory are kept on disk the
   first time a trial command changes them; `/exile trial restore` puts them back.)
2. Set the character up, any mix of:
   - `/exile trial loadout load <name>`: a whole loadout from `exile-trials/loadouts/<name>.json`.
   - `/exile trial skill <skill|all> <level>`, `/exile trial perk <id>`, `/exile trial perks <skill|all>` (every perk
     of the skill up to its level), `/exile trial attribute <vitality|stamina|focus> <points>`.
   - Gear from `/give`, the creative inventory (then `/gamemode survival`), or a loadout.
   - `/exile trial loadout save <name>` keeps what you built for next time.
3. Summon or walk to the boss and fight it. The record opens on its reveal, or on the first blow traded with it
   (`/exile trial watch <entity>` records anything, a Warden or a mini-boss, from now).
4. When the boss dies (or you leave it for a minute, or type `/exile trial stop`) the fight is written and chat shows
   your numbers with **[Copy summary]** (the summary JSON) and **[Copy path]**. `/exile trial heal` makes you whole
   between attempts.
5. Hand the file (or the summary, or several lines of `index.jsonl`) to the assistant with what you felt.
6. `/exile trial off`, then `/exile trial restore` to get your own character back.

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
  - `context`: the boss's Resonance mode, phase at the start, the director's tell cap.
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
    {"slot": "offhand", "item": {"id": "minecraft:shield", "count": 1}}
  ]
}
```

Slots: `hotbar.0` to `hotbar.8`, `pack.9` to `pack.35`, `head`, `chest`, `legs`, `feet`, `offhand`. Items are
vanilla's item codec (`id`, `count`, `components`), so Tinkers tools and prefabs keep their materials: save one from
the game to see its form. Perk ids autocomplete in `/exile trial perk`.

## Limits

- Curios slots (rings, ammo) are not in loadouts, backups or the fight log yet
  ([#2076](https://github.com/cybersicilian/exilecraft/issues/2076)).
- Not yet played: [#2077](https://github.com/cybersicilian/exilecraft/issues/2077) is the first recorded fight.
- Blow names come from the code (`FoundryKeeperEntity.startClap`): readable to an assistant with the repo, terse
  without it.
- Health taken is read from the body a tick after the hit, so a heal in the same tick hides that much of it.
