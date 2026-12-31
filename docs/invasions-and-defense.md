# Invasions, what they leave, and base defence

Ian, 2026-11-29: "Let's figure out more invasions / raid type events and flesh that out, as well as content that
comes from it and the base defense system."

This builds on [warfare.md](warfare.md) (Superb Warfare's fortifications, traps, crewed guns and towers), [invasions-and-command.md](invasions-and-command.md) (the invasion framework, the Hollowed Muster and
the Command Post) and [ammo-and-turrets.md](ammo-and-turrets.md) (ammo stores and the turret core). It answers the
first two open calls on #423 (more invasions; who moves in after a victory) and gathers the per-rung events already
sketched in [the Acts 5 onward mechanics](inspiration/2026-11-29-acts-5-onward-mechanics.md) (#533) into one roster.
Status: **all four calls decided** (Ian, 2026-11-29); next is building it (#555, #556, #557).

## What exists

| Piece | Where | State |
| --- | --- | --- |
| Nightly bands with a named leader who escapes, comes back and learns a Trick (fire ward, climbers, shields, ranged, sappers) from how its last band died | Legends `raids/RaidManager`, `RaidDirector`, `Trick`, `DeathCause` | Built |
| Invasions: herald at dusk, waves from different sides, a boss bar of points, breachers, victory flag, defeat at the second dawn (Safety lost) | Legends `raids/invasion/`, `legends/invasions/*.json` | Built; four rosters, the Hollowed Muster (#421 playtest), the Cinder Host (Friends&Foes' Wildfire, #1166), Smog Night (MineTorio's biters, #1146), the Drowned Muster (Alex's Caves' Deep Ones, #1240), the Wreckers (#1172) and the Long Toll, summoned by a toll (#1171); Storm Night (#2702), the Undermining and the Gleaning (#557) written, not compiled |
| Leaders: an invasion's leader comes with a wave as a barred miniboss (its own health bar, AttackDirector grace, party scaling, BossArena's leash, its invasion's verb, its own drop) | Legends `raids/invasion/InvasionLeader`, the file's `leader` | Built (#1166) for the Wildfire and the Stackfed; written 2026-12-09, not compiled: the Gleaning's elder (`blink`) and the Eclipse's Starfallen (`crater`); GameTests unrun |
| Raid forces: a nightly band drawn from a force instead of vanilla mobs, by the town's air, its biomes and the act of the players near it; MineTorio's biters are the polluter band, the kobolds come from swamps and caves and lay snares | Legends `raids/RaidForce`, `raids/ForceHabits`, `legends/raid_forces/*.json` | Built (#1146, #1284); in-game unverified |
| Biters played for horror: burrowers erupt inside a smoky town (not through concrete), a biter pack thickens the fog and chitters before it's seen, nests blight and creep toward the polluter, the biter dimension is a midnight hive whose Queens and Overminds hunt | Legends `raids/Eruption(s)`, `raids/Dread`, `raids/DreadHunt`, `raids/client/Dread*`; Exile Core `pollution/NestBlight`; data pack dimension type | Built 2026-11-30 (#1327); in-game unverified; Ian's calls #1328 |
| Faction standing: each town's reputation with each force, by gifts, trade and kills; friendly towns are spared its bands and musters | Legends `factions/`, `legends/factions/*.json`, exile-rules `FactionStanding` | Built (#1239); in-game unverified (GameTest unrun); envoys built (#1281: a member moves in as a resident with a shop, closed at hostile; GameTest unrun); recruits built (#1282: an allied faction's fighters enlist as Command units, fed its wants from the stores; GameTests unrun) |
| Turrets: arrow turret, CBC fire control; gun turret and coin turret planned | Core `defense/` | Built (#477, #478, #505 open) |
| Sentries for Summoning: Spark post 3, Frost spire 4, Grave bell 5, Storm coil 7, Perch crystal 8 | [combat-classes.md](progression/combat-classes.md) | Designed (#543) |
| The watch (guards per eight people), Command Post orders and roles (mender, hauler, guard, medic) | Commons, Exile Command | Built |
| Disaster relief: stores spoil, Safety falls, relief asks go up, helpers are remembered | Legends `relief/` ([weather.md](weather.md)) | Built |
| The muster reads the walls: one `RaidRole` list for invasions; an edge survey that reads eight stretches of a town (wall height, hard or soft, lip, footing, guns); each wave after the first strikes the least-ready side; the herald names the specialists coming; an opt-in `muster` block buys waves from a threat budget | exile-rules `defence/` (`RaidRole`, `Front`, `EdgeWalk`, `WeakPoints`, `Muster`, `Approach`); Legends `raids/defence/WallSurvey`, `raids/invasion/InvasionMuster`, tag `#exile_legends:defence_turrets` | Built 2026-12-02 (below); JUnit run outside Gradle; `WallSurveyGameTest` unrun; no shipped invasion uses `muster` yet. Plan: [plans/tower-defence-deepening.md](plans/tower-defence-deepening.md) |

What is missing: only one invasion, attackers that only test one thing (is the wall hard?), nothing an invasion
leaves behind but a flag, and no defence piece made for a particular threat.

## Rules every invasion keeps

1. **One verb each.** Like bosses and materials, each invasion asks one thing of the town's defence that no other
   asks first: hold a hard wall, stop climbers, stop diggers, guard the stores. Two invasions with the same verb are
   a collision. Later invasions combine verbs that came before.
2. **Lean per piece, many pieces.** Each invasion is a data file, its mobs (most already planned elsewhere), at most
   one new raider role, and one drop. No invasion adds a new mechanic layer.
3. **An honest herald.** The herald at dusk names the side, the force and the roles coming ("Sappers march with
   them"), so the day before is spent building the right answer. Nothing spawns inside the walls or in a player's
   sight.
4. **The drop builds its own answer.** What an invasion drops makes the piece that beats it best, so the first one
   is hard and the repeats get easier. That is the farm loop players come back for.
5. **They come back (Ian, 2026-11-29: "each one isn't necessarily a one and done").** An invasion is never used
   up. Once unlocked it stays in the pool and returns on its own chance and cooldown, at any town, for the rest of
   the game, so a late-game night can still bring the Shard Brood. Winning sets its flag the first time; every win
   drops a banner.
6. **Losing costs the town, not the player.** A lost invasion sacks the town through the relief system that
   disasters use already, so friends can rally to it afterwards.

## Framework additions (Legends)

All of this is fields on the invasion file plus one goal per role. Nothing else changes.

**Roles, shared with the bands.** Today the bands' roles pick a mob type (a spider climbs, a creeper saps) and the
invasion's roles are just fighter and breacher. Merge them into one `RaidRole` with a behaviour goal per role that
can go on any mob, so a Hollowed vindicator can dig and a band leader's Trick and an invasion's role are the same
thing.

| Role | What it does | First seen |
| --- | --- | --- |
| Fighter | Marches on the target and fights what it meets | Built |
| Breacher | Breaks soft blocks (doors, planks, glass) in its way | Built |
| Lander | Comes ashore at its own landing point along the town's shoreline, then fights: the waterfront is the wall; none lands behind a harbour boom | Built (#1172, boom #1295), the Wreckers, Act 4 |
| Climber | Climbs any wall face; it can't climb past an overhang | Built (#1906); Shard Brood, Act 2 |
| Sapper | Digs under the wall at its lowest point, through blocks softer than stone bricks | Built (#1906); Undermining, Act 3 |
| Thief | Goes for the stores, takes a stack and runs for the edge of town; carries it until killed | Built (#1906); Gleaning, Act 4 |
| Arsonist | Throws fire at flammable blocks in range | Built (#1906); Cinder Host, Act 5 |
| Flier | Flies over walls; dives at whoever stands in the open | Marches at its weak point (#1906); a mob that can't fly marches as a fighter; Storm Night, Act 5 |
| Bombard | Sets up 40 to 64 blocks out behind a shield bearer and shells the walls | Starfall Muster, Act 8 |

**Built (2026-12-02): one list.** exile-rules' `defence/RaidRole` holds every role above plus the line's `ranged`
(archers) and `shield` (shield bearers), and `erupter` (biters, #1327). Invasion files name roles from it
(`"role": "climber"`); an unknown role fails the file.

**Built (2026-12-03): roles on any mob, shared with the bands (#1906).** A raider's role is a set of goals put on
whatever mob carries it (Legends `raids/roles/`, `RaiderRoles`), kept in its persistent data so it survives a reload.
The nightly bands use the same list now (`RaidDirector.Role` is retired; a force file's `melee` and `shielded` keys
read as fighter and shield), so a leader's Trick and an invasion's role are one thing.

- **Each marches at its weak point.** Five bearings are read across the side the wave or band comes from (exile-rules
  `Assault`, `EdgeWalk.meet`); each role aims two blocks outside the stretch it pulls hardest toward, then marches on
  the target. Stuck at something it can't walk past, its role works it.
- **Climbers** climb the face they press against, whatever mob they are; a lip is a ceiling they hang under. They
  are heard and seen climbing: a scrape in the block's own sound and grit falling off the face.
- **Sappers** tunnel: straight through what is softer than stone bricks, down beside what is harder, along under the
  wall and up past it. Three courses of hard footing, or water or lava, stop them. Each block takes time, cracks and
  sounds; underground, a low rumble and the ground's dust rise over the tunnel, so a defender who looks can follow
  it. Every block dug is told to `RaiderRoles.onDig` listeners (the listening drum, #1907).
- **Breachers** break doors, planks and glass in front of them, as before.
- **Thieves** go for the nearest store with anything in it (any block with an item handler, not a strongbox), lift its
  biggest stack into their hand and walk out; killed, they drop it whole, and past 48 blocks out they are gone with it.
  A thief carrying a stack can't teleport (#555), so the Gleaning's endermen have to be caught on foot. The strongbox is the `#exile_legends:strongboxes` block tag: Exile Core's bound chest (#556).
- **Fire-throwers** throw a fire charge every four seconds at something that burns, once near the town.
- **Archers** of any kind keep 6 to 14 blocks off and shoot, unless the mob shoots its own way (skeletons, and the
  `#exile_legends:own_ranged` entity tag: the biters' spitters).
- **Shield bearers** turn shots that come at them from in front (within 60 degrees); from the side or behind they hit,
  so the answer is to flank them. This replaced the bands' three-in-four chance from any side.
- Landers and erupters keep their own arrival; bombards are not built yet.

`RoleGameTest` (written, not run): a climber tops a lipless four-high wall and hangs under a lipped one; a sapper digs
through earth and stops at a stone-brick footing three deep; a thief lifts a stack and drops it when killed; a
climbers band's climber gets the same goal.

**Built (2026-12-02): the muster reads the walls.** Three steps, each in exile-rules with no Minecraft types:

1. **The edge survey** (`EdgeWalk`, Legends' `WallSurvey`). Eight bearings, an eighth of a turn apart from the
   herald's side, each walked in from the muster ring (48 blocks) toward the hall (6 blocks) the way a mob walks: it
   steps up one block, drops into ditches, floats on water, and stops at the first thing it can't pass. That thing is
   the stretch's front: its height (1.5 blocks or more is a wall; a fence counts), whether every block is too tough
   for a breacher (stone holds, planks don't), whether a block juts out over the outer face at the top (a lip), how
   many blocks under it are too tough to dig (stone bricks or tougher, water or lava; up to 3), and how many turrets
   (`#exile_legends:defence_turrets`: the pack's, MineTorio's, Guardian Beam's) cover its top. Trees are walked
   round. Unloaded ground reads open. Loaded chunks only; nothing is generated.
2. **Weak points** (`WeakPoints`). Each role's pull, 0 to 1, toward each stretch: climbers to a wall with no lip,
   breachers to a soft one, sappers to a shallow footing, fighters and archers to where the fewest guns are, shield
   bearers to where the most are. Roles with nothing to read yet (thieves, fire-throwers, landers) pull evenly.
3. **The approach** (`Approach`). The first wave comes from the side the herald named. Each later wave comes from
   the side its roles pull hardest, weighted by the points each brings, never the side the wave before came from.
   Where the edge doesn't choose (no walls yet, all sides alike, an invasion from the water) the waves turn 135
   degrees each time, as they always have.

**The herald names the roles** (rule 3): the Chronicle's line names the specialists coming ("drums were heard to the
north of Brackwater: the Hollowed Muster was gathering, and breachers march with it"). Fighters go without saying.

**The `muster` block** (opt-in, in place of `waves`): `"muster": {"budget": [12, 18, 24], "roster": [{"entity",
"role", "points", "act"}]}`. Each wave spends its budget (for one player; half again per extra player, at most three
times, as groups scale) on the roster's kinds open at the act of the furthest-along player near the town. The line
(fighters, archers, shield bearers) takes at least 40%; each specialist role gets a share by how open the town is to
it, at most 35%, and at least a trickle. The herald names the roles its waves would bring against the walls as they
stand at dusk; the waves are bought only among those, against the walls as they stand when each comes. So a day
spent building lips cuts the climbers that come, and nothing comes that wasn't named. A `muster` takes no `climb`.
The shipped invasions keep their hand-written waves; the on-screen sieges and new rosters are its first users.

**`when`.** Beside `unlock` (a flag) and `chance`: `night` (default), `thunder` (a thunderstorm night), `new_moon`,
`day`, `pollution` (the region above Core's pollution line), and `first_on` (a flag whose setting brings the
first one at once: a hangar opened, a Reach key taken; after that it recurs like the rest). The world holds at most
one invasion a night, and a town rests 5 days after one, or after anything as loud (10 after two close together: the
pace, [exile-ai.md](exile-ai.md) § The pace, #1718). **Built (#1146):** the pollution line, as `min_pollution`
(an invasion is heralded only at a town whose air pressure, the mean over 4 chunks round its centre, clears it);
`requires` (mods the file waits for); and `unlock` may name a Commons flag (`killed/minecraft:wither`) as well as
Frontier's `boss/` flags. **Built (#1240):** `when: new_moon` (heralded the night before a new moon, day % 8 = 3, so
it comes on it); `biomes` (ids or `#tags`, as a raid force's: only a town with one near it is heralded); `from:
water` (the herald and each wave take the nearest side with open water 48 blocks out, else the land as usual); and
`drop` (an item and a count that each invader killed leaves, rule 4). **Built (#1171):** `when: summoned`, with
a `summon` block (`sounds`, sound event ids, and a `volume`): never heralded and never rolled, it begins the moment
the toll at a town at night is loud enough (within five seconds, the loudest of those sounds from each place, added
up; heard in the town or within 48 blocks of its centre), so a sound level calls it, not one item. `climb` (`step`,
`last`): past the file's last wave that wave comes again with every count times 1 + step for each wave past it
(rounded, never fewer), up to wave `last`; a summoned night's climb stops at the wave on the field when its toll
rings loud again or at first light. `drops` (a list of `wave`, `item`, `count`): what each invader killed in that
wave or deeper leaves on top of `drop`, so the deeper wave pays more. **Written, not compiled (#2978):** `when: day`
(heralded the night before like a night one; it begins at the town's next daylight) and `when: first_on` (needs an
`unlock` flag: the first comes at once, day or night, at a watched town that fits, with no chance or pace to wait on;
after that it is heralded like a night one).

**`leader`** (built, #1166; [terraria/bosses.md](progression/terraria/bosses.md) thin spot 5). Every Terraria event
ends on a boss-sized enemy; ours end on their leader. The file's optional `leader` names an `entity` that comes once
with one `wave` (the last by default) and counts its `points` (default 10) toward the invasion's bar, so the invasion
isn't won until it falls. On top of that it is a miniboss, all from machinery that exists:

- **Its own bar**, named (`name`), over its health, shown to everyone the invasion's bar is shown to; its name floats
  over its head. `health` multiplies its own max health (default 1: a mob that is a miniboss already, the Wildfire).
- **Grace** (Frontier's `AttackDirector`, BRIEF rule 4): a player it just hit for a fifth of their health or more
  takes none of its hits for two seconds. No stun-lock.
- **Party scaling** (Core's `PartyScaling`, x(1 + 0.75(n − 1)) for the players within 48 blocks, never lowered).
- **A leash** (Frontier's `BossArena`): pulled more than 80 blocks from the town's centre it drops its target, walks
  back and heals a hundredth of its health a second. It can't be dragged off to a pillar, and the town can fall back
  behind its walls (the way out).
- **Its verb** (`verb`), its invasion's verb made its own. `none`: its own mob's fight under the bar (the Wildfire's
  four blaze shields). `stack_fed` (Smog Night): while the air of the chunk round the stack it marched on is at or
  over `feeds_above` (default: the invasion's own `min_pollution`), a trail of smoke runs from the stack to it (the
  tell; its bar reads "fed by the stack") and it takes half of every hit. Scrub the stack's chunk or shut the stack
  down and the trail goes out with a hiss: **clean the stack it feeds on**.
- **Its own `drop`**, on top of the invasion's, and a Chronicle line naming who brought it down.

**`target`.** What the force goes for: `centre` (default), `stores` (Commons stockpiles), `loudest` (the block
making the most sound nearby), `polluter` (the machine adding the most pollution) or `players` (those in the
open). **Built (#1146):** `centre` and `polluter`, shared by invasions and raid forces (`RaidTarget`). The polluter
is Exile Core's `PollutionAccess.polluter`: the strongest emitter in the dirtiest chunk within 4 chunks of the town,
else that chunk's middle on the surface, else the centre when the air is clean. It is fixed when the band or the
invasion sets out, and the waves march and breach toward it. **Built (#1172):** `block`, for invasions only (a raid
band refuses it): `"target": "block", "block": {"id": "<block or #tag>", "health": 20}` names a machine with a block
entity. Only a town with one within 4 chunks of its centre is heralded (found among the loaded chunks' block entities,
no block scan); the waves march on the nearest one and walk right up to it; each check (2 s) every invader within 2.5
blocks strikes it once, its cracks show, and at `health` blows it breaks. The invasion is **lost** the moment the
machine is gone, broken by the invaders or by anyone. It is the Backlash's field (roster 16); the file waits on the
Harmonizer (#13).
**Written, not compiled (#2978):** `stores`, `loudest` and `players`, for invasions only (`InvasionTargets`). `stores`
is the nearest block entity within 4 chunks of the centre with anything in it that isn't a strongbox (the thief's
rule); once it is emptied the waves move on to the next. `loudest` is the loudest block sound (a bell, a machine)
heard within 64 blocks of the centre in the last ten seconds, heard only while such an invasion is under way; the
goal follows it each check, so ringing the alarm bell at a killing ground draws them there. With `players` each
invader goes for the player nearest it near the town (not creative or a spectator), and sets on one it can see within
16 blocks. The Gleaning goes for the stores and Storm Night for the players; the Hush and the Eclipse use `loudest`
and `players` once their mobs exist.

**Standard-bearer** (built 2026-12-10, #1909; not compiled). The last wave carries one standard-bearer: its first
invader that isn't a breacher wears a black banner and glows (a night that stops at dawn names one from the wave on
the field then). Killed, it drops that invasion's war banner (below). `InvasionAftermath`, `InvasionAftermathGameTest`.

**Sacked** (decided, Ian, 2026-11-29; built 2026-12-09, #555). A defeat sacks the town through `relief/ReliefHooks`
like a disaster (`ReliefHooks.sacked`, the `sack` disaster in `ReliefRules`): 15% of every store is taken (thieves'
stolen stacks come on top), Safety falls by the invasion's own loss and no more, two relief asks go up for the two
goods it lost most of (grain and timber if it had nothing), the reeve's letter goes out and the Chronicle records it.
The sack's pace is the invasion's (`PaceHooks.SACKED`), not counted twice. A thief who reaches the edge of town is
gone with its stack, counted in the sack; while it carries one it can't teleport (an enderman thief walks out like any
other, `RaiderRoles.onEnderTeleport`). Written, not compiled: `ReliefRulesTest` (JUnit) and
`ReliefGameTest.aSackedTownLosesAShareOfItsStoresAndAsksForRelief`.

## The roster

Seventeen designs (the Drowned Muster added 2026-11-30, [mob-uses-and-factions.md](mob-uses-and-factions.md), #1240; factions' standing, #1239; the Wreckers and the Backlash added 2026-11-30 from the Terraria audit, [terraria/world-and-events.md](progression/terraria/world-and-events.md) thin spots 5 and 6, #1172; the Long Toll from thin spot 3, #1171). The Hollowed Muster, the Cinder Host, Smog Night, the Drowned Muster, the Wreckers and the Long Toll are built; the rest are data on the framework above once their mobs exist. The leaders of the Gleaning (Act 4), the Cinder Host (5), Smog Night (7) and the Eclipse (8) are barred minibosses (#1166, `leader` above).

| # | Invasion | Act | When | Who comes | Verb (what it tests) | Target |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | **The Hollowed Muster** | 1 | After the Tolling Ring, night | Hollowed: pillagers, vindicators, a witch, an evoker, a ravager | Hold a hard wall (breachers) | Centre |
| 2 | **The Shard Brood** | 2 | After the Splinter Matriarch, night | Shardlings and brood mothers from the Dissonance | Stop climbers (a lip on the wall) | Centre |
| 3 | **The Undermining** | 3 | After the Mossback Engine, night | Creeper kin from below: Creeper Overhaul's cave and dripstone creepers | Stop diggers (foundations, water) | Centre |
| 4 | **The Gleaning** | 4 | After the Foundry Keeper, new moon | Endermen (Enderman Overhaul's kinds), led by an elder | Guard the stores, catch the runner | Stores |
| 5 | **The Cinder Host** | 5 | After the Slag Regent, night | The Nether: a Wildfire (Friends&Foes) leading blazes and piglin brutes | Fire (stone roofs, water) | Centre |
| 6 | **Storm Night** | 5 | After the Gale Orrery, thunderstorm night | Gale-riders | Fliers (roofs, anti-air) | Players |
| 7 | **The Hush** | 6 | After the Warden, night | Blind listeners from the Otherside | Sound (quiet machines, lure them) | Loudest |
| 8 | **Smog Night** | 7 | After the Wither, a town over the pollution line | MineTorio's biters: biters, spitters, chargers, burrowers, bombardiers, behemoths, a tanker | Guard the stacks, clean the air | Polluter |
| 9 | **The Starfall Muster** | 8 | After the Ender Dragon, night | Hollowed and Starborn, with bombards | Siege from range (sortie or counter-fire) | Centre |
| 10 | **The Eclipse** | 8 | One day in ten after the Seal breaks | Starborn elites in daylight | A hunt, not a siege: elites with one trick each | Players |
| 11 | ~~**Hangar crews** (three)~~ | 9 | Struck: Ian, 2026-12-05 (#533 call 4, hangar musters too extra) | | | |
| 12 | **Reach incursions** (four) | 10 | First when its key is taken, then recurs | The Reach's mobs, with its hazard over the town for the night | Defend under the Reach's hazard | Centre |
| 13 | **The Last Muster** | 11 | First when the fourth key is taken, then recurs until the Hollow Star falls | Every Hollowed role at once; Hollowed defectors fight for the town | The final exam | Centre |
| 14 | **The Drowned Muster** | 4 | After the Foundry Keeper, new moon, seaside towns | Deep Ones: deep ones, knights, mages | Hold the water side (sea wall, iron portcullis on the water gate) | Centre |
| 15 | **The Wreckers** | 4 | After the Foundry Keeper, any night, seaside towns | Drowned crews out of the Ice Maze: drowned and Aquamirae's tortured souls, all landers | Hold the whole waterfront (a sea wall along the shore, a harbour boom, coast guns) | Centre |
| 16 | **The Backlash** | 2-3 | While a Harmonizer runs at the Dissonance's edge | Shardlings | Keep a working machine alive (walls round it, turrets, wards) | Block (the Harmonizer) |
| 17 | **The Long Toll** | 6-7 | After the Warden, summoned: a toll loud enough at a town at night | The Hollowed and their casters, in waves that climb past the file's last | Hold as long as you choose (the whole defence, scored by the wave you stop at) | Centre |

Notes, one per row:

1. **Hollowed Muster.** As built. Its herald now names breachers, and its last wave carries the standard.
2. **Shard Brood.** Shardlings are the Dissonance's planned mob (Shardglass). Climbers scale any face, so the
   answer is an overhang: a wall with a one-block lip, or barbed coping, which knocks a climber off and cuts it.
3. **Undermining.** Creepers that learned to dig come up from the caves under a town. Sappers tunnel at the wall's
   lowest point and blow inside. A wall with three blocks of foundation, or water or lava beneath it, stops them;
   the listening drum, made from their rumble sacs, warns where they dig. **Written, not compiled (#557):**
   `legends/invasions/undermining.json`, three waves of Creeper Overhaul's cave and dripstone creepers, every one a
   sapper, after `boss/mossback_engine`; each leaves a rumble sac. The wild sac drop stays (DESIGN-CALLS).
4. **Gleaning.** Endermen come at new moon, lift a stack from the stores and walk for the edge of town, the stack
   held in their arms where everyone can see it. One carrying can't teleport, so it can be caught (the fair tell).
   Strongboxes are passed by, and a thief killed in town drops what it carried. Its leader, an elder, is a barred
   miniboss whose verb is **catch it before it blinks**: it carries the best stack and can't teleport while it holds
   it (#1166; a `verb` of its own once the Thief role exists, #555). **Written, not compiled (#557):**
   `legends/invasions/gleaning.json`, three new-moon waves after `boss/foundry_keeper`: endermen and Enderman
   Overhaul's cave endermen as thieves, its scarabs and spirits as fighters, and the elder (its End enderman at three
   times its health) leading the last wave. The elder's own verb is still to come.
5. **Cinder Host.** The Nether answers the Slag Regent's fall (built, #1166: `legends/invasions/cinder_host.json`;
   needs Friends&Foes). Four waves of blazes, whose fire charges are the arsonists' fire until the Arsonist role
   lands (#555), and piglin brutes, the breachers, who don't zombify here. **The Wildfire** comes with the last wave
   as a barred miniboss: its own four blaze shields under the bar, grace and the leash. Stone and tile roofs,
   water and menders are the answer; a burnt store goes through relief like a wildfire. Each invader killed leaves a
   cinder pitch; eight arrows round one make eight pitch arrows, the arrow turret's fire round (written, not compiled: #2980).
6. **Storm Night.** Gale-riders (the Orrery's weather) dive at players in the open and above the treeline. Roofed
   walks, archers and turrets set to fliers first answer them (the storm lens fitting was cut for the turret card's Fliers peg, #2981; Storm Night stays: Ian, 2026-12-11, #3325). **Written, not compiled (#2702):** `legends/invasions/storm_night.json`,
   three waves of fliers after `boss/gale_orrery`; `when: thunder` (now built) brings a thunderstorm over the town as
   it begins. The rider's dive is told (a stall, wings up, a shriek) and straight; it won't dive at anyone under a roof
   or a canopy, and turrets set to fliers first pick it. Each rider leaves 1 to 3 feathers for the arrows.
7. **The Hush.** Listeners go to the loudest block in town: a running Create machine, a bell, a fight. Dampers
   quiet the machines. To draw them into a killing ground, ring the alarm bell there or loose a Trapper's lure arrow
   (one lure, no separate lure block: design call, 2026-11-29).
8. **Smog Night.** MineTorio's biters go for the worst polluter in the region, as Factorio's attack groups do
   (#1146, built: `legends/invasions/smog_night.json`). After the Wither (`killed/minecraft:wither`), only at a town
   whose air pressure is at least 0.25; four waves of Act 7's ground force, small biters up to behemoths and a
   tanker. No worms (they guard nests and don't march) and no flyers (the biter dimension's; fliers are Storm
   Night's verb). Waves scale with players watching like every invasion's; cumulative pollution doesn't scale them
   (Ian: raids only, #1115). Scrubbers lower the line (canon), and turrets by the stacks hold them. **The Stackfed**
   (#1166), a behemoth biter at three times its health, leads the last wave: fed by the stack it marched on, it takes
   half damage until the town cleans that stack (`stack_fed` above); it drops eight soot. **Played for horror
   (2026-11-30, #1327):** `dark_only`, so its waves come only in the dark and the wave on the field at first light
   is its last; its wave-2 burrowers are `erupter`s that come up out of the earth near the stack over a town at 0.4
   (`eruption` below); and a pack of biters near thickens the fog and is heard chittering before it is seen.
9. **Starfall Muster.** Bombards set up out of turret range behind shields and shell the walls. The town sallies
   (a Command Post sortie) or counter-fires: the spotter's glass lets a commander call fire control's cannons on a
   spot.
10. **The Eclipse.** A daytime hunt, not a siege: each elite has one Resonance trick, and their drop is open: Resonant
    motes, the war engines' old summon ingredient, were dropped (Ian, 2026-12-05, #533 call 2). Its last elite walks out of the Starwake as a barred miniboss whose
    trick changes with the crater it stands in, the Starwake's one fight (#1166; a `verb` of its own once the
    Starborn and the Eclipse exist).
    **Written 2026-12-09, not compiled (#2287):** `legends/invasions/eclipse.json`, by day after the Dragon, on the
    players, every invader Starborn (the file's `variant`); The Starfallen leads with `crater`. Act 9's roster is
    `engine_crews.json` (the war engines' crews, after `boss/sapper_leviathan`; stand-in mobs until #563).
11. **Hangar crews. Struck** (Ian, 2026-12-05, #533 call 4: hangar musters too extra). Each was to combine two earlier
    verbs (climb and breach, bombard and breach, dig and burn) for the old Act 9 trio.
12. **Reach incursions.** Taking a key brings that Reach's force home, and it keeps coming back, with its hazard over the town
    (gusts, radiant heat, arcing, glare). The defence has to work under it: the Stormwire's arcing reaches turrets.
13. **The Last Muster.** Every Hollowed role at once, before the Dark Realm. Hollowed townsfolk (defectors) stand
    with the guards. It returns while the Hollow Star stands; when the Star falls the creed is broken and every
    Hollowed invasion stops for good (the story's Hollowed arc). The others go on.
14. **The Drowned Muster.** Alex's Caves' Deep Ones come up out of the sea (#1240, built:
    `legends/invasions/drowned_muster.json`). After the Foundry Keeper (`boss/foundry_keeper`, Act 4, the Deep Ones'
    ledger act), on a new-moon night, only at a town with an ocean or a beach within 48 blocks (`#minecraft:is_ocean`,
    `#minecraft:is_beach`). The herald points to the water, and each wave musters on open water where the town has
    some. Four waves: deep ones, then knights (the breachers) and mages. The answer is a sea wall on the shore and
    Macaw's iron portcullis across the water gate (the pack has no harbour chain; knights break the wooden one). Each
    invader killed leaves two abyssmarine, the Deep Ones' ruin stone, which the masonry table cuts into the wall. A
    town friendly with the Deep Ones is passed by (`legends/factions/deep_ones.json`).
15. **The Wreckers.** Terraria's pirate invasion (#1172, built: `legends/invasions/wreckers.json`; left out without
    Aquamirae). After the Foundry Keeper, on any night, at a town with an ocean or a beach near it; the herald points
    to the water. Every group is a **lander**: on each of sixteen bearings with open water 48 blocks out, the first dry
    ground walking in (no nearer the centre than 16) is a landing point, and each invader comes ashore at one of them
    at random, so a wave lands all along the waterfront at once. That keeps it apart from the Drowned Muster, whose
    new-moon waves rise together at one spot on the water and test the water gate: the Muster asks for a gate, the
    Wreckers for a whole shore. Four waves of drowned, then tortured souls (worth two). Each invader killed leaves one
    gunpowder from the barges' wet stores, the coast guns' powder. **The herald lights the shore** (#1295): from the
    herald till they come, a light burns at night over every landing point, seen from the town, so the night before
    shows which stretches they will land on (a stand-in for the Lighthouse landmark, which worldgen hasn't built; when
    it is, its lamp can be the light). **The harbour boom** (#1295) is the answer that isn't a wall: a line of
    `#exile_legends:harbour_booms` (a vanilla chain, waterlogged at the surface, or Dusty Decorations' wooden or glass
    buoys) across the water closes every bearing it crosses, so no lander comes ashore behind it and the shore lights
    there go out. Boom the harbour and they land on the open beaches where the guns are; boom every bearing and the
    landers come in at the wave's muster on the water instead, one spot, as the Drowned Muster does. No new block.
16. **The Backlash.** Terraria's Old One's Army (#1172). While a Harmonizer purifies the Dissonance's edge, the
    Dissonance sends shardlings at it; if it breaks, the ground takes back what it cleaned. The framework is built
    (`target: block` above); the file waits on the Dissonance, its shardlings and the Harmonizer (#13). Its draft:
    `{"name": "The Backlash", "target": "block", "block": {"id": "exile_frontier:harmonizer", "health": 30},
    "waves": [shardlings...]}`, with an unlock on the Splinter Matriarch. A Backlash lost should also undo the
    Harmonizer's cleaning (the Harmonizer's side, #13).
17. **The Long Toll.** Terraria's pumpkin and frost moons (#1171, built: `legends/invasions/long_toll.json`), the one
    night the players choose. After the Warden (`killed/minecraft:warden`), a toll loud enough at a town at night
    calls it at once: Eternal Nether's netherite bell (4.5) or Alloyed's bronze bell (5) alone, or three village bells
    rung together (2 each, any three places), against a line of 4.5; one alarm bell never does. Five waves of the
    Hollowed and their casters (pillagers, vindicators breaching, illificers, a witch, Iron's archevoker and cultists,
    an evoker, then a ravager and a necromancer), then the fifth again 15% bigger each time up to the fifteenth. Ring
    the toll again and the wave on the field is the last; first light ends the climb too; clear the field to win. Each
    invader leaves a silver coin, four more from the sixth wave and a gold coin from the eleventh. Its answer is all of
    the defence at once (turrets, sentries, a killing ground, the Command Post), which is why it pays in coin and not a
    piece of its own. Three days' rest after one. Unlike Aequus's Demon Siege (left out) it upgrades nothing.

The nightly bands go on between invasions. Each band now belongs to a force: it is a small detachment of one
unlocked invasion's force (Hollowed bands after the Muster, shardling bands after the Brood), and before any
invasion is unlocked it is the generic band that ships today. A leader's Trick picks from the same roles, so a band
that came back with sappers digs the way the Undermining does.

**Built (#1146): raid forces.** A force is data, `legends/raid_forces/<name>.json`: a leader list and a list per
band role (melee, shielded, ranged, climber, sapper), each entry an entity id and the act it joins at; a
`min_pollution` line, a `target` and `requires`. A town whose air clears a force's line, watched by a player who has
reached the act of its first fighter (Exile Core's `Acts`), draws that force: the band's roles are filled from its
lists (a role with nobody yet sends a melee kind), led by its latest-act leader, and they march on its target. The
band's size is still `RaidDirector.bandSize` of the raid pressure, which already counts the town's air, the
level's evolution (#1115) and the town's riches, eased while the town is hurt (#1719), so no force scales its own
numbers. A leader keeps its force when it comes back. The one
force so far is **the biters** (`biters.json`, MineTorio): air pressure 0.1, on the polluter; small biters from
Act 3, medium biters and spitters 4, chargers and burrowers (the sappers) 5, big biters, big spitters and
bombardiers 6, behemoths and tankers 7. Biters climb, so they fill the climber role; worms and flyers stay out.
Without MineTorio the file is left out and bands are as before.

**Eruptions (built 2026-11-30, biters played for horror, #1327).** A force's or an invasion's optional `eruption`
(`{"min_pollution": 0.4, "share": 0.34, "delay_seconds": 30, "warning_seconds": 3}`, Legends `raids/Eruption`,
glue `raids/Eruptions`) brings part of the attack up out of the ground inside the town instead of marching it in.
In a force, over a town at the line, `share` of the band (at least one) is drawn from its `sapper` role, once a
sapper's act has come (the biters' burrowers, Act 5); in an invasion, its groups with `"role": "erupter"` do (Smog
Night's burrowers). After the delay a spot 6 to 24 blocks from the band's target, inside the town's ground, is chosen;
the earth there trembles for the warning (its dust, a dull knock, chittering below, so the defenders see where), and
they burst out and join the band or the bar. Only through earth (`#exile_legends:burrowable`), never through
MineTorio's concrete, even two blocks under (`#exile_legends:stops_burrowers`): with nowhere open, they march in from
the muster. A band or invasion that ends first takes its waiting erupters with it, and a band isn't beaten while some
are still on their way. Kept in memory, so a restart drops them. Whether any built floor should keep them out, or
only concrete, is Ian's (#1328). A force's optional `lair` (a `core` block on a
patch of `ground`, #1277) is what an escaped leader's lair is built from: an escaped biter leader founds a MineTorio
biter spawner on coarse dirt, a real nest to clear; with no `lair`, or a core that isn't registered, it's the
raiders' camp. A force's optional `biomes` (ids or `#tags`, #1284) draws it only to a town with one of them
near it, on the surface or up to 48 blocks under it; its optional `snare` is a block each member lays once, at its
feet, within 32 blocks of its target. **The kobolds** (`kobolds.json`, Mobs of Mythology) come to towns by a swamp
or a cave (`#c:is_swamp`, `#c:is_cave`): kobolds from Act 1, warriors from 2, all melee, and each lays a snare
(`exile_legends:snare`) that holds the first player or townsperson who walks into it for 3 seconds and is spent;
monsters step over it, it drops nothing and rots after a day. A smoky town by a swamp still draws the biters (the
higher line wins), and a town friendly with the kobold warrens draws neither their bands nor their snares. A town that hangs a force's war banner gets no more
bands from that force (below).

## What invasions leave behind

| Invasion | Drop | What it makes | Resident after the first win |
| --- | --- | --- | --- |
| Hollowed Muster | Its mobs' drops (as now) | Nothing new: stone holds | **The Wallwright**, a captive freed from the muster's cage: sells portcullises and coping, and later each act's defence pieces (written, not compiled: `exile/townsfolk/wallwright.json`, #557) |
| Shard Brood | Brood barbs | **Barbed coping** (a wall-top block with a lip; built, of iron barbs, #1907) | |
| Undermining | Rumble sacs | The **listening drum**: set near a wall, it hears digging within 24 blocks, points at it and gives a signal to ring the alarm (built, #1907) | |
| Gleaning | The stolen stacks back; the elder's own Enderman Overhaul drops | The answer is the **strongbox**, the iron-banded bound chest, which thieves pass by (built, #556) | |
| Cinder Host | Cinder pitch (one an invader, #2980); the Wildfire's crown (a vanity trophy, per the fauna ledger) | **Pitch arrows**: the arrow turret's fire round (eight arrows round a cinder pitch; written, not compiled, #2980) | **The piglin prisoner**, a captive freed from the Host's train: sells Nether goods (quartz, soul sand, magma cream, nether wart, crying obsidian) for copper (written, not compiled: `exile/townsfolk/piglin_prisoner.json`, #2996) |
| Storm Night | Feathers (for the arrows that answer it) | The turret card's **Fliers** peg (the storm lens fitting was cut, #2981); kept (Ian, 2026-12-11, #3325) | |
| The Hush | Hush husks | **Damper** (machines within 4 are silent to listeners) | |
| Smog Night | Soot (canon: carbon black for rubber and ink); eight from the Stackfed (built, #1166) | | **The Hollowed defector**: from Act 7 on, any won Hollowed invasion may leave one who asks to move in; sells what the Hollowed make and tells their side (written, not compiled: `exile/townsfolk/hollowed_defector.json`, after the Wither in a town the Wallwright lives in; sells the illificers' gun fittings, #557) |
| Starfall Muster | Spotter's glass (its drop waits on this roster, #557) | Fitted to the Command Post: mark a spot and every fire control in range shells it (written, not compiled, #2983) | |
| The Eclipse | Open: Resonant motes were dropped (Ian, 2026-12-05, #533 call 2) | | |
| ~~Hangar crews~~ (struck, #533 call 4) | | | |
| Reach incursions | That Reach's material, at a low rate | A second source of each key's material | |
| The Last Muster | The broken creed (a lore item) | The Chronicle's last Hollowed line | Defectors stay |
| Drowned Muster | Abyssmarine, two per invader (built, #1240) | The **sea wall**, cut at the masonry table; Macaw's iron portcullis on the water gate | |
| Wreckers | Gunpowder, one per invader (built, #1172) | Powder for Create Big Cannons coast guns along the shore | |
| Backlash | Chosen with its file (waits on #13) | What guards the machine | |
| Long Toll | Coin by wave: a silver coin each, four more from wave 6, a gold coin from wave 11 (built, #1171) | Whatever defence the town buys; the score is the wave it stopped at | |

**War banners** (decided, Ian, 2026-11-29). Every invasion's standard-bearer drops its banner. Hung inside a town,
it stops that force's nightly bands at that town: the force has been beaten there, and its small parties keep away.
The invasion itself still comes back (rule 5). Its bestiary weaknesses also show to anyone within 16 blocks. One of
each kind counts per town, so a town with every banner is left to the invasions alone, and a wall of banners in the
town hall is the record of what it has beaten. **Built 2026-12-10 (#1909), not compiled:** `WarBanners`, a black
banner named for its invasion and marked with its id (custom data, kept on the block and back on the item by Legends'
`black_banner` loot table). Placed inside a town it is noted against the town, and a force whose faction musters that
invasion draws no bands there (`ForceHabits.choose`); a noted banner is forgotten once its loaded chunk no longer
holds it. Within 16 blocks of a hung banner the bestiary shows its invasion's members' weaknesses and resistances,
as a mounted trophy does (`WarBanners.revealsNear`, added beside the trophy wards through
`ExileServices.addWeaknessReveal`; #3191, not compiled).

**Faction standing** (built, #1239; Ian's call: reputation by trade, not a truce; design in
[mob-uses-and-factions.md](mob-uses-and-factions.md) § 4). Each force is also a faction, `legends/factions/<name>.json`:
its `members` (entity ids), the `forces` and `invasions` that are its, a `start`, the `wants` its members accept as
gifts (items or `#tags`) and `locked`. Each town holds a standing with each faction from −100 to 100, starting at
`start` (exile-rules `FactionStanding`, saved in Legends' `FactionStandings`):

| Standing | At this town |
| --- | --- |
| Hostile (below −25) | Its bands come as now, and its muster when unlocked |
| Wary (−25 to 25) | Its members near the town (its ground and 32 blocks round it) leave its people be unless struck; bands still come |
| Friendly (25 and up) | No bands from its forces and no muster from its invasions at this town; a member moves in as a resident (#1281) |
| Allied (60 and up) | Its fighters can be enlisted as the town's units, paid in its wants (#1282) |

A gift is one of the faction's wants handed to a member (use it on the member): +5 to the nearest town in that
dimension, three a day per town and faction (a fourth is refused). A barter or a sale at the faction's resident counts
+2 as trade (#1285). A member killed by a player on or near a town's land costs that town −10, a resident or recruit −30
(marked by persistent data `exile_legends.faction_role`); raiders and invaders don't count, since their deaths are war.
The herald notes a kill once a day ("… will remember this") and the Chronicle each step between tiers
(`legends/chronicle/factions.json`). A `lifted_by` boss's death lifts every town to at least wary: Umvuthi's fall does
it for the Umvuthana, who start hostile. Open factions: the Deep Ones and the kobold warrens (start wary), the Umvuthana
(start hostile). Locked, always hostile: the Hush, the Gleaning and the Cinder Host (Ian), and the Hollowed and the
biters (default). A war banner still stops a force's bands at a wary or hostile town, as above.

**Recruits (#1282).** At an allied town a player sneaks and hands one of the faction's fighters (its file's
`"recruits": {"entities", "max"}`: the Deep Ones' knights, the Umvuthana's raptors; up to 4 per town) one of its
wants. It enlists as an Exile Command unit (`exile_command.enlisted`): the town's posts order it, it guards until given
another role, and the town's golems and guards don't take it for a monster. Each day it eats one of the wants from the
stores within 24 blocks of it, else of the town's hall; after three dry days in a row, or as soon as the town falls
below allied, it goes home, its own mob again. Once a commander puts it in a squad with a supply crate (#1049), its
want comes from that crate instead of the stores.

**The Chronicle** already records wins and losses; each invasion gets its own lines in
`legends/chronicle/invasions.json`.

## Base defence

### Each threat and its answer

The defence system is this table: one answer per threat, each something built in the world.

| Threat | The answer | From |
| --- | --- | --- |
| Fighters | Walls, light, guards, turrets; barbed wire and claymores make the killing ground, mortars break waves outside | Acts 0 to 4 |
| Breachers | Stone walls; Macaw's portcullis for the gate, wired to the alarm bell | Act 1 |
| Climbers | A one-block lip; **barbed coping** | Act 2 |
| Sappers | Three blocks of foundation, or water or lava under the wall; the **listening drum** warns | Act 3 |
| Thieves | **Strongboxes** (the bound chest); guards posted at the stores; haulers bring back what thieves drop | Act 4 |
| From the water | A sea wall on the shore; Macaw's iron portcullis across the water gate | Act 4 |
| Landers | A sea wall along the shore; a **harbour boom** (chains or buoys across the water) closes the shore behind it; coast guns on the open beaches | Act 4 |
| Arsonists | Stone and tile roofs, water, menders; from Act 7 the CIWS shoots their fire down (Superb Warfare) | Act 5 |
| Fliers | Roofed walks; turrets on the card's Fliers peg; archers | Act 5 |
| Listeners | **Dampers** on machines; the alarm bell or a lure arrow at a killing ground | Act 6 |
| Polluter-hunters | Scrubbers; turrets at the stacks | Act 7 |
| Bombards | A sortie from the Command Post (Superb Warfare's vehicles, Act 9); counter-fire with the **spotter's glass** and mortars; the CIWS shoots shells down | Act 8 |

### The defence ladder, act by act

What a town can field, from the existing docs plus the pieces above (new ones in bold):

| Act | Walls and gates | Turrets and sentries | People |
| --- | --- | --- | --- |
| 0 | Palisade, light | Arrow rack | |
| 1 | Stone walls, Macaw's portcullis, **alarm bell**, barbed wire | Arrow turret, gun turret (#478) | The watch, the Command Post, **the Wallwright** |
| 2 | **Barbed coping** | | |
| 3 | **Listening drum**, sandbags, dragon teeth, claymores, C4 | CBC fire control, Guardian Beam, Ars turrets (#384), Spark post | Menders and haulers |
| 4 | **Bound chest** (the strongbox), **harbour boom** | Frost spire, mortar, Type-63 rocket battery | |
| 5 | Stone roofs | **Pitch arrows**, Grave bell, TOW | |
| 6 | **Damper** | Lure arrow (Trapper) | |
| 7 | Scrubbers | Storm coil, H/PJ-11 CIWS | **The Hollowed defector** |
| 8 | | **Spotter's glass**, Perch crystal | |
| 9 | | Wireless resupply | |

### New pieces

Eight, each small, each on something that exists (the content-rules pass of 2026-11-29 cut the Core portcullis,
the lure bell and the gleaner's cowl; see `docs/progression/DESIGN-CALLS.md`, invasions):

- **Alarm bell** (Act 1, built 2026-12-03, #1922). A cast-iron bell hung from an oak arm, Exile Command's
  `exile_command:alarm_bell` (planks, a chain and three iron), not the village bell (gold, Act 2). Rung by hand, by an
  arrow, by a redstone pulse, by a guard who sees an invader (it runs to the nearest bell within 48 blocks) or by the
  battle peg in a Command Post, it tolls across the town (its own sound, heard 96 blocks off, so it never counts
  toward the Long Toll) and sets the town's alarm to battle: townsfolk and workers shelter, the guards muster at the
  bell, and invaders within 48 blocks glow a moment. A herald sets the alarm to alert; it doesn't ring the bell.
  (Bells call stars down in this world, and the Hush comes to them.)
- **The gate is Macaw's wooden portcullis** (Act 1, already gated, #570), not a new block. The alarm bell's wired
  switch drops it shut; guards hold it, since breachers can break wood.
- **Barbed Coping** (Act 2, #1907). To make three sections of `exile_core:barbed_coping`, place Superb Warfare barbed
  wire between two iron rods over three stone bricks. Its barbed lip projects a quarter block in the direction you
  face as you set it. A climber can't climb past the lip, and one whose head meets it is cut (4, `exile_core:barbs`)
  and thrown down and out. The wall survey reads it as a lip where the lip leans out (`#exile_legends:overhangs`).
- **Listening drum** (Act 3, built 2026-12-03, #1907). `exile_core:listening_drum`: a rumble sac stretched over a
  banded drum on iron feet, dried peas on the skin and a brass needle over it (a rumble sac, planks, a brass nugget
  and iron nuggets). Until the Undermining is built, rumble sacs come from cave and dripstone creepers (Creeper
  Overhaul) killed by a player. Each block a sapper digs within 24 blocks makes the skin shiver and the peas jump, the
  drum booms, and the needle swings to point at the dig; while it hears, and 5 seconds after, it gives a redstone
  signal, stronger the nearer the dig, so a wire from it rings the alarm bell. `ListeningDrums.watched` tells the
  weak points layer which footings a drum covers.
- **Strongbox: the bound chest** (Act 4, built 2026-12-03, #556). `exile_core:bound_chest`, one more storage box on
  `StorageBoxBlock`: a timber chest banded in iron (the infrastructure metal) with a brass lock, one row of nine, from
  planks and four iron ingots. It is in `#exile_legends:strongboxes`, so raiding thieves pass it by and rob the other
  stores; it opens as any store does, and nearby storage reads it like the rest. Named so, not "strongbox", since the
  Plundering perk has that name (docs/plans/tower-defence-deepening.md, call 4).

Each of the three shows its how-to card, standing by it, the first time you look at it (#1885).
- **Pitch arrows** (Act 5). An arrow that sets targets alight, through the existing arrow launcher and `Turrets`
  rules. The storm lens, a turret fitting that picked fliers first, was cut (2026-12-11, #2981): the turret card's
  Fliers peg does it. The pitch arrow is written, not
  compiled (#2980): `defense/PitchArrowItem`, an `ArrowItem` in `#minecraft:arrows` that leaves bow, dispenser or turret
  alight as a Flame bow's arrow does, so vanilla's arrow sets what it hits burning for 5 s.
- **Damper** (Act 6, from hush husks). Machines within 4 blocks are silent to listeners.
- **Spotter's glass** (Act 8, Exile Command). Fitted to a post: mark a spot in the view and every fire control
  in range shells it. Written, not compiled (#2983): used on a command post, the glass fits it (`CommandPostBlock.SPOTTER`;
  broken, the post gives it back). The prep list's pegs then hold the glass: click it, then a spot the post sees, and
  every Core fire control within a cannon's range (48) of the spot lays its cannon on it and fires for 20 s
  (`TurretBlockEntity.call`, `CoreTurrets.shell`); no sight line of its own is needed. It drops from the Starfall
  Muster once that roster is written (#557).

And one view (built, #1908): the Command Post gets a **weak points** layer, toggled like the town edge, that marks where the wall
fails each role the herald named: soft blocks for breachers, faces with no lip for climbers, shallow foundations for
sappers, flammable roofs for arsonists, stores outside strongboxes for thieves. The herald says what is coming, and
the layer says where the town is not ready.

### After the fight

Built and joined up: menders put back what was broken from the stores, haulers bring in the drops, the medic tends
the hurt, and a lost invasion sacks the town into relief (#555), where friends who bring goods are remembered.

## Scaling and fairness

- Group size scales the waves as now (`InvasionPlan.count`). Town tier picks the roster's size (`min_tier`), so a
  hamlet doesn't face the Last Muster's full count.
- An invasion only starts at a town a player is near (as now), so friends who are away don't come back to a sacked
  town they never saw coming.
- At most one invasion a night across the world, and 5 days' rest for a town after one.
- **Repeats.** Each invasion keeps a record per town, like a band leader's. A repeat after a win comes one step
  bigger (capped at three steps), and brings one Trick answering how most of its force died last time
  (`DeathCause` to `Trick`, as the bands do): burnt last time, it comes fire-warded. So the answers built for it
  still matter, but the town has to keep more than one. A repeat after a loss comes at the same size.
- The answers still make repeats easier than the first: the first time is the test, and later times are the farm
  for drops and banners.
- **Built 2026-12-10 (#1909), not compiled:** `InvasionRecord`, per invasion per town in `InvasionData`. A file's
  groups and a muster's budgets grow by `Muster.budget` steps; the trick turns a share of each wave's fighters as a
  band's does (`RaidDirector.band`), fire ward wards them all, and the herald names the trick's role. The Hollowed
  Muster's `"ends": "boss/hollow_star"`: the Star's fall ends it. JUnit `InvasionRecordTest`.

## Build plan

| Piece | Owner | Issue |
| --- | --- | --- |
| Shared `RaidRole` with a goal per role; `when`, `target`, standard-bearer, `sacked` into relief, world spacing; heralds name roles | Exile Legends | #555 |
| Barbed coping, strongbox, pitch arrows, damper, listening drum (the storm lens was cut, #2981) | Exile Core | #556, #2982 |
| The alarm bell (built, #1922), spotter's glass and the weak points layer (built, #1908) | Exile Command | #556 |
| Rosters 2 to 13 as data, the Wallwright and the defector (Frontier `exile/townsfolk/`); war banners are #1909's | Legends, Frontier | #557 (each roster waits on its mobs; Undermining, Gleaning, Wallwright and defector written) |
| Leaders as barred minibosses: the `leader` block, the Wildfire and the Stackfed built; the elder and the Eclipse elite with their invasions | Legends | #1166 |
| Ian's calls below | Ian | #554 |
| The muster reads the walls: shared roles, edge survey, least-ready side, the herald's roles, the `muster` block (built 2026-12-02); what follows (role behaviours, weak points layer, aftermath, on-screen sieges) | exile-rules, Legends, Command | [plans/tower-defence-deepening.md](plans/tower-defence-deepening.md) |

## Open calls for Ian

1. **The roster.** Decided (Ian, 2026-11-29): keep all thirteen, the Eclipse and the Reach incursions included.
2. **Losing.** Decided (Ian, 2026-11-29): a lost invasion sacks the stores through relief, as under Sacked above.
3. **War banners.** Decided (Ian, 2026-11-29): a banner stops that force's nightly bands at its town, not a damage
   bonus.
4. **How much Hollowed.** Decided (Ian, 2026-11-29: "move some"): three move. The Undermining goes to creeper kin
   from the caves, the Gleaning to endermen, the Cinder Host to the Nether under a Wildfire. The Hollowed keep the
   three that carry their arc: the Muster (Act 1), the Starfall Muster (8) and the Last Muster (11).
