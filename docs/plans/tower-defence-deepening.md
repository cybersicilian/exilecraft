# Tower defence, deepened (plan)

Ian, 2026-12-02: "Let's flesh out the NPC mechanics, the CK3 mechanics, and the tower defense mechanics." This is the
tower-defence lane. Siblings: [npc-deepening.md](npc-deepening.md) (NPCs) and the CK3 lane (realm politics).
The CK3 lane owns the off-screen war and the trigger. This lane owns the siege as it is played.
Running the town and its defence from the Command Post (alarm states, guard posts, turret cards, plans that
builders raise from the stores) is [command-post-rts.md](command-post-rts.md). Its phase 5 is phase 3 here.

The aim is to make defending a town a real tower-defence game. The town is warned and has a day to prepare. Waves are
bought from a threat budget. Raiders read the defences and go for real targets and weak points. Each defence piece
answers one role. Defenders take orders from the Command Post. Ammo, upkeep and repair cost something. It scales with
the party and is fair as the player sees it. And a fight leaves something behind.

Built with this plan: phase 0, "the muster reads the walls" ([invasions-and-defense.md](../invasions-and-defense.md)
§ Framework). State words used below: **reachable** (players meet it in a normal game), **compiled** (in the code but
nothing in play calls it, or nothing ships that uses it), **doc** (designed only). Every row was checked by reading the
code on 2026-12-02.

## 1. What exists

| Piece | Where | State | Note |
| --- | --- | --- | --- |
| Nightly bands with a leader who escapes, returns, and learns a Trick from how its band died | Legends `raids/RaidManager`, `RaidDirector` (`Role`: melee, shielded, ranged, climber, sapper), `Trick`, `DeathCause` | Reachable | The bands' roles only pick a mob type. They have their own list, separate from `RaidRole` |
| Invasions: herald a day ahead, waves 48 blocks out, a kill bar, victory flag, defeat at the second dawn | Legends `raids/invasion/InvasionManager`, `InvasionPlan`, `InvasionSpawner`; six files in `legends/invasions/` | Reachable | Hollowed Muster playtested (#421). The others are unverified in game |
| Roles with a behaviour: breacher (breaks soft blocks), lander (#1172), erupter (#1327) | `InvasionSpawner.breach`, `landings`, `erupt` | Reachable | Every other role marches as a fighter |
| `when`: night, new_moon, summoned (a loud toll, #1171). `target`: centre, polluter, block | `InvasionDefinition.When`, `raids/RaidTarget` | Reachable | thunder, day, pollution, first_on, stores, loudest, players: **doc** |
| Leaders as barred minibosses | `InvasionLeader` | Reachable | GameTests unrun |
| Raid forces by biome and air; MineTorio biters as the polluter band; the biters' horror | `raids/RaidForce`, `ForceHabits`, `Eruption(s)`, `Dread*` | Reachable | Unverified in game |
| Faction standing spares friendly towns; envoys; recruits enlist as Command units | `factions/` | Reachable | GameTests unrun |
| Turrets: arrow turret, fire control (Create Big Cannons), coin turret (#505). They aim at raiders first and draw ammo from containers they touch | Core `defense/` (`TurretBlockEntity`, `ArrowLauncher`, `CannonFireControl`, `CoinLauncher`); rules `Turrets`, `Ammo`, `AmmoRefill` | Reachable | All three have recipes. MineTorio turrets (gun, laser, flamethrower, artillery) and Guardian Beam turrets come from their mods |
| Command Post: tactical view, fog of war, town-edge layer, squads (shield wall, volley, upkeep), orders (lookout, combat), roles (mender, hauler, guard, medic) | `mods/exile-command/` (`client/TacticalView`, `TerritoryLayer`, `squad/`, `order/`, `role/Repairs`, `DamageLedger`); rules `command/` | Reachable | Menders put back blocks raiders broke, from the stores |
| Harbour boom: no lander comes ashore behind chains or buoys | tag `exile_legends:harbour_booms` | Reachable | #1295 |
| Disaster relief | Legends `relief/ReliefHooks` | Reachable for disasters; the sack written 2026-12-09 (#555), not compiled | A lost invasion sacks the town (`ReliefHooks.sacked`): 15% of every store, two relief asks, on top of the pace (`PaceHooks.SACKED`) and Safety |
| Realm siege: `Siege` step raises `SiegeRaised` when players are near; `SiegeOutcome` feeds the result back | rules `realm/step/Siege`, `realm/event/RealmEvent` | Compiled | No mod code consumes it |
| #556 pieces: alarm bell, barbed coping, listening drum, strongbox, pitch arrows, storm lens, damper, spotter's glass, weak points layer | [invasions-and-defense.md](../invasions-and-defense.md) | Doc | Two names are taken: `strongbox` is a Plundering perk, `storm_lens` is the Gale Orrery's item (Frontier) |
| Repeats keep a per-town record, standard-bearer, war banners, sacked | Legends `raids/invasion/InvasionRecord`, `InvasionAftermath`, `WarBanners`; `relief/ReliefHooks.sacked` | Written 2026-12-10, not compiled (#1909); banners stop their faction's bands; bestiary weaknesses near a banner not yet | #555, #557, #1909 |
| Summoning sentries | [combat-classes.md](../progression/combat-classes.md) | Doc | #543 |
| MineTorio bot network: construction robots mend biter damage | MineTorio itself; calls in #1336 | Reachable (the mod's own) | Not tied to invasions or the Command Post |
| Raider war engines (bombard role) | doc | Doc | Superb Warfare guns are the town's, not the raiders' |
| **Phase 0 (this plan):** one `RaidRole` list; edge survey; weak points; least-ready side; the herald names roles; the `muster` block | rules `defence/`; Legends `raids/defence/WallSurvey`, `raids/invasion/InvasionMuster` | Compiled. Reachable after the next build: herald roles (every invasion), approach (land invasions) | No shipped file uses `muster` yet. JUnit passes outside Gradle; `WallSurveyGameTest` unrun |

## 2. Genre mechanics, mapped

| Mechanic | From | Verdict | Why (the one verb) |
| --- | --- | --- | --- |
| Wave preview before the fight | Kingdom Rush | **Keep** (built) | The herald names the side and the roles: *prepare* |
| Call the next wave early for a bonus | Kingdom Rush | **Merge** | Summoned nights already let players call the fight (the Long Toll). No second dial |
| Tower slots with upgrade trees | Kingdom Rush | **Cut** | Pieces go anywhere. Their grades are the acts (automation tiers stay) |
| Barracks soldiers who block the path | Kingdom Rush | **Merge** | Command squads (`ShieldWall`, `Volley`) hold a stretch |
| Lives lost per leak | Kingdom Rush | **Cut** | A leak costs the town: Safety, the sack, relief (rule 6) |
| Swarms go for the weakest wall | They Are Billions | **Keep** (phase 0, 1) | Raiders read the edge: *find the gap* |
| Noise draws the horde | They Are Billions | **Keep** (planned) | The `loudest` target and dampers (#556) |
| Final wave from every side | They Are Billions | **Merge** | It becomes the leader's wave on a siege's last night (phase 5) |
| Pollution draws attacks; nests spread | Factorio | **Keep** (built) | Smog Night, the polluter target, nest blight |
| Biters evolve over time | Factorio | **Merge** | A roster kind's `act` sets when it joins the muster |
| Turret creep onto nests | Factorio | **Keep** (built) | Turrets and fire control already reach nests |
| Construction bots rebuild walls | Factorio | **Merge** | Command menders. MineTorio's construction robots, which Ian kept for repairs and blueprints (#1336) |
| Ammo logistics | Factorio | **Keep** (built) | Turrets draw from containers they touch, refilled by haulers |
| Sieges with sappers and siege engines | Dwarf Fortress | **Keep** (phase 1, 5, 8) | The sapper role, on-screen sieges, bombards |
| Cage and weapon traps | Dwarf Fortress | **Merge** | Superb Warfare's barbed wire and claymores. The survey counts them (phase 7) |
| Ambushes on the road | Dwarf Fortress | **Cut** | Raid bands and Via Romana encounters cover it |
| Raids unlocked by bosses | Valheim | **Keep** (built) | `unlock` flags |
| No raid without a player at base | Valheim | **Keep** (built) | Invasions start only near players |
| Horde night on a fixed schedule | 7 Days to Die | **Merge** | The herald and the pace. No fixed clock (every threat is warned anyway) |
| Zombies hit the weakest block in the path | 7 Days to Die | **Keep** (phase 0, 1) | Breachers go for soft walls. A wall is only as hard as its softest block |
| Demolishers that explode at walls | 7 Days to Die | **Merge** | The sapper and the bombard |
| Kill bar that fills | Terraria | **Keep** (built) | The invasion bar |

## 3. Gaps

| Gap | Phase |
| --- | --- |
| Only breachers, landers and erupters act on their role. Climbers, sappers, thieves, fire-throwers, fliers, archers, shield bearers and bombards march as fighters | 1 |
| Bands and invasions use two role lists | 1 |
| A wave musters on the weak side, but it still marches at the centre or target, not at the gap | 1 |
| Nothing built answers climbers, sappers, thieves or listeners yet. The survey reads lips, footings and guns made of plain blocks only | 2 |
| Players can't see what the raiders read | 3 |
| The survey counts a turret with no ammo or no power as a gun | 3 |
| Nothing is left after a fight: no standard-bearer, no banner, no sack, no repeat record | 4 |
| Realm wars resolve sieges off screen even when players are at the town | 5 |
| Biters, nests and MineTorio's robots don't use the edge or the Command Post | 6 |
| Traps and lures don't change where waves go | 7 |
| Raiders have no war engines. The town's vehicles have no crews | 8 |

## 4. Phases, riskiest first

Each phase is one issue (drafts in §6). Rules go in `libs/exile-rules` with JUnit tests. Wiring goes in Legends,
Command or Core, with a GameTest where the behaviour happens in the world.

| # | Phase | Value to players (mostly multiplayer) | Where | Done when | Size |
| --- | --- | --- | --- | --- | --- |
| 0 | **The muster reads the walls** (built) | Waves strike the least-ready side, the herald names the specialists, and a day spent building changes the next night | rules `defence/`; Legends `raids/defence/`, `InvasionMuster` | JUnit passes (rules 23, Legends 5); `WallSurveyGameTest` passes; a herald line names breachers for the Hollowed Muster | M |
| 1 | **Roles act, bands share them** | Climbers scale lipless walls, sappers tunnel under shallow footings, thieves run for the stores, archers stand off. Each role at the gap it pulls to. One player can't cover every side | rules `defence/RoleGoal` (pure choice of goal block); Legends `raids/roles/` (one goal per role, added to any mob); `RaidDirector.Role` → `RaidRole` | GameTests: a spider sent as a climber tops a lipless 4-high wall and stops at a lipped one; a sapper digs under dirt and stops at stone bricks; a thief takes a stack from a chest and is killed carrying it. A band with the CLIMBERS Trick uses the same goal | L |
| 2 | **Pieces that answer roles** (#556 in part) | Every role has something to build against it: coping for climbers, a listening drum against sappers, an alarm bell to call the guards in | Core `defense/` (blocks); `WallSurvey` reads them (coping counts as a lip, a drum marks its stretch as watched) | GameTests: coping reads as a lip; climbers that touch it fall; a drum rings the bell when a sapper digs within 24 blocks; the bell calls guards to it | M |
| 3 | **Weak points layer** (with the prep list: [command-post-rts.md](command-post-rts.md) phase 5) | The Command Post shows what the raiders read, before the herald and after it: one color per role, the side the next wave will strike, dry turrets marked | Command `client/WeakPointsLayer` (next to `TerritoryLayer`); a packet carrying the eight `Front`s; `WallSurvey` counts only turrets with ammo or power | Toggling the layer shows eight stretches with an icon per open role; a turret with nothing to fire stops counting; a GameTest checks the armed count | M |
| 4 | **Aftermath** | A win drops the force's war banner from its standard-bearer. A loss sacks the stores and friends can bring relief. A repeat comes bigger with a Trick against how it died | Legends `raids/invasion/` (standard-bearer, per-town record into `Muster.budget` steps); `relief/ReliefHooks.sacked` (relief owner's file); war banner item (#557) | GameTests: standard-bearer drops the banner; LOST takes 15% of stores and raises two relief asks; a second win's budget is 1.25x | M |
| 5 | **On-screen siege** | When a realm house besieges a town with players at it, the siege becomes a two-night invasion bought from the attacker's culture roster. The defenders hold the town's standard | Legends `raids/siege/` consuming `SiegeRaised`; muster files per culture; the result goes back as `SiegeOutcome` | GameTest: a `SiegeRaised` at a town with a player heralds a siege; winning returns `attackerWon=false` to the realm. Off-screen sieges are unchanged | L |
| 6 | **Biters and robots** | Biter waves pick the side with fewest guns and swarm it. MineTorio's construction robots and Command menders share one repair list | Legends `raids/RaidForce` (biters use `Approach`); Command `role/Repairs` reads MineTorio's robot port if present | A biter band musters on the unguarded side in a GameTest; damage from one fight is mended once, not twice | S |
| 7 | **Killing grounds** | Wire and claymores make a stretch cost more for fighters. A lure (the alarm bell, a lure arrow) lets the town choose where a wave goes | `Front` gains `traps`; `WeakPoints.pull` for fighters falls with traps; the lure sets `Approach`'s side for one wave | JUnit: a trapped stretch pulls fighters less. GameTest: a rung bell turns the next wave to its side | M |
| 8 | **War engines and crews** | Late bombards set up 40 to 64 blocks out behind shield bearers and shell the walls. The town sallies out with crewed guns and vehicles from the Command Post | Legends bombard goal; Command `squad/` crews for Superb Warfare guns | GameTest: a bombard sets up out of arrow range and fires; a crewed gun ordered from the post fires at it | L |

Order: phase 1 first because mob goals on arbitrary mobs are the biggest unknown (pathing cost, modded mobs that
ignore goals). If climbing or digging can't be made reliable on modded mobs, phases 2, 3 and 7 shrink to the roles
that work. Phases 3 and 4 can run beside phase 2. Phase 5 needs the CK3 lane's trigger, phase 6's robots no longer wait: #1336 is answered.

## 5. Calls for Ian

**Decided by Ian, 2026-12-02 (card):** an on-screen siege is won by breaking the attackers' bar or holding to the second dawn, and lost if the town's standard falls (#1910). **2026-12-05 (cards):** the player's own sieges stay off screen for now (call 3), and MineTorio's robots repair and build blueprints (call 5, #1336). The other calls stand at their defaults.

Only choices that are his. Every one has a default already in effect or planned.

| # | Call | Options | Default (recommended) |
| --- | --- | --- | --- |
| 1 | How do waves pick their side? | (a) read the defences: each wave after the first goes where its roles pull hardest, warned by its horn; (b) the old fixed 135° turn; (c) the herald names every wave's side ahead | **(a)**, as built. It is what makes walls a puzzle. The horn still warns each wave, and with no walls it is the same as (b) |
| 2 | How is an on-screen siege won? | (a) break the bar; (b) hold until the second dawn; (c) either. In every option it is lost if the town's standard falls | **(c)** |
| 3 | When the player's house besieges a town, is that played too? | (a) no, it stays off screen; (b) a siege camp the players lead, the same mechanics reversed | **Ian, 2026-12-05: (a)**, off screen for now |
| 4 | Two #556 names are taken | Strongbox (a Plundering perk) and storm lens (the Gale Orrery's item): (a) rename the defence pieces to **bound chest** and **sky sight**; (b) the Orrery's storm lens becomes the turret fitting itself | **(a)**. One name per thing; the Orrery's lens keeps its verb |
| 5 | MineTorio defence (#1336) | Radar keep/cut; electric poles; robots repair only; two magazines or three | **Ian, 2026-11-30 and 2026-12-05:** one radar (Create Things and Misc's), poles stay cut, robots repair and build blueprints, uranium rounds added. Built in 423b6599 |

Already decided, so not asked again: the four calls in [invasions-and-defense.md](../invasions-and-defense.md) § Open
calls (the roster, losing, war banners, how much Hollowed).

Decided by sensible default and recorded here, not asked:

- The six shipped invasions keep their hand-written waves. `muster` is for sieges and new rosters.
- A muster's line keeps 40% of its budget, and no specialist gets more than 35%, so a town that has answered every
  specialist still has a fight.
- From the water the edge isn't read. Landers have their own shore rules.

## 6. Issues (filed 2026-12-02)

Phase 0 (built, the muster reads the walls): [#1929](https://github.com/cybersicilian/exilecraft/issues/1929).

**P1. Raider roles act on any mob, and the bands share them** [#1906](https://github.com/cybersicilian/exilecraft/issues/1906)
- Built 2026-12-03: see docs/invasions-and-defense.md, "Roles on any mob, shared with the bands". JUnit in exile-rules
  `AssaultTest`; `RoleGameTest` written, not run. Bombards are not built.
- What: one behaviour goal per `RaidRole`, added to any raider whatever its mob: climber, sapper, thief, arsonist,
  flier, ranged, shield. Retire `RaidDirector.Role` for `RaidRole`, so a band's Trick and an invasion's role are the
  same thing. Each raider marches at its role's weak point (`WeakPoints.worst` on that side), not only the centre.
- Why: today four roles act and the rest march as fighters. The herald names roles that then do nothing.
- Where: new `mods/exile-legends/.../raids/roles/`; a pure goal-target chooser in `libs/exile-rules/.../defence/`;
  `RaidManager` (band spawn: role → goal); `InvasionManager.sendWave` (the role goal per group).
- Done when: GameTests: a climber tops a lipless 4-high wall and stops at a lipped one; a sapper digs through dirt
  and stops at stone bricks; a thief takes a stack and drops it when killed; a CLIMBERS band uses the same goal.
  Relates to #555.

**P2. Defence pieces the survey reads: coping, listening drum, alarm bell** [#1907](https://github.com/cybersicilian/exilecraft/issues/1907)
- What: barbed coping (a wall-top block with a lip; a climber touching it falls), the listening drum (marks digging
  within 24 blocks and rings the bell), the alarm bell (calls guards to it, sends other roles home, alerts the post).
  `WallSurvey` reads coping as a lip and a drum as a watched footing.
- Why: rule 1 needs an answer you build for each role. Today only plain blocks answer them.
- Where: `mods/exile-core/.../defense/`; `mods/exile-legends/.../raids/defence/WallSurvey`; Command `role/` (the
  guards' muster at the bell).
- Done when: GameTests for each piece, and `WallSurveyGameTest` covers coping as a lip. Part of #556.

**P3. The Command Post's weak points layer** [#1908](https://github.com/cybersicilian/exilecraft/issues/1908)
- What: a layer toggled like the town edge. It shows the eight stretches with an icon for each role that pulls there,
  the side the next wave will strike, and turrets that are out of ammo or power. The survey counts only armed
  turrets.
- Why: the herald says what is coming, and the layer says where the town isn't ready. Icons before words.
- Where: `mods/exile-command/.../client/` (next to `TerritoryLayer`); a server → client packet with `List<Front>`;
  `WallSurvey.turrets` filters to armed turrets via `TurretBlockEntity` and the mods' block entities.
- Done when: the layer draws in the tactical view; a turret with nothing to fire stops counting (GameTest). Part of
  #556.

**P4. Aftermath: standard-bearer, war banner, sack, repeats** [#1909](https://github.com/cybersicilian/exilecraft/issues/1909)
- What: the last wave carries a standard-bearer that drops the force's war banner. A LOST invasion fires a sacked
  disaster (15% of stores, two relief asks). Each town keeps a per-invasion record. A repeat after a win comes one
  step bigger (`Muster.budget` steps, at most 3) with a Trick from how most of its force died.
- Why: rules 4 to 6 of invasions-and-defense.md. Today a fight leaves only a flag.
- Where: `raids/invasion/` (record, standard-bearer); `relief/ReliefHooks` (owned by the relief work: add
  `sacked(server, town, stolen)`); `InvasionManager.end`, a one-line call.
- Done when: GameTests for the banner drop, the sack and relief asks, and a bigger repeat. Relates to #555 and #557.

**P5. Realm sieges played on screen** [#1910](https://github.com/cybersicilian/exilecraft/issues/1910)
- What: consume `SiegeRaised`. When players are at the besieged town, herald a two-night siege bought by `muster`
  from the attacker culture's roster, with the town's standard as a `block` target. Report `SiegeOutcome` back.
- Why: CK3-style wars reach the town the players stand in, as a tower-defence fight.
- Where: new `mods/exile-legends/.../raids/siege/`; muster files `legends/sieges/<culture>.json`; the realm glue
  (CK3 lane) hands the event over.
- Done when: a GameTest raises a siege at a town with a player, the siege runs, and the outcome returns. Off-screen
  sieges are unchanged.

**P6. Biters and robots join the defence** [#1911](https://github.com/cybersicilian/exilecraft/issues/1911)
- What: biter bands muster with `Approach` on the side with the fewest guns. Command menders and MineTorio's
  construction robots share one repair list.
- Why: the factory-sim direction keeps biters for base defence. Today they ignore the walls.
- Where: `raids/RaidForce`, `raids/RaidManager` (band muster side); Command `role/Repairs`, `DamageLedger`.
- Done when: a biter band musters on the unguarded side (GameTest); a broken block is mended once. The band half landed 2026-12-05; the robots' half landed 2026-12-09 (Core `api/RepairCrews`, Compat `minetorio/RobotRepairs`, Command `compat/CoreRepairs` in the mender).

**P7. Killing grounds and lures** [#1912](https://github.com/cybersicilian/exilecraft/issues/1912)
- What: `Front` counts traps (wire, claymores) on a stretch. They lower the fighters' pull. A rung alarm bell or a
  lure arrow sets the next wave's side.
- Why: lets the town choose where to fight, the tower-defence verb that walls alone don't give.
- Where: rules `defence/Front`, `WeakPoints`, `Approach`; `WallSurvey` (a trap tag); the bell from P2.
- Done when: JUnit shows a trapped stretch pulls fighters less; a GameTest shows a rung bell turning the next wave.

**P8. War engines and crews** [#1913](https://github.com/cybersicilian/exilecraft/issues/1913)
- What: the bombard role sets up 40 to 64 blocks out behind a shield bearer and shells the walls. Command squads crew
  Superb Warfare guns and vehicles for a sortie.
- Why: the Act 8 threat in the roster (Starfall Muster). Its answer is a sortie, not another wall.
- Where: Legends `raids/roles/` (bombard); Command `squad/` (crews).
- Done when: GameTests: a bombard sets up out of arrow range and fires; a crewed gun ordered from the post fires.

## 7. Wiring left in other sessions' files

| File (owner) | One-line step | Phase |
| --- | --- | --- |
| `raids/RaidManager.java` (uncommitted edit by another session) | Spawn band roles as `RaidRole` and muster bands with `InvasionMuster`-style `Approach` over `WallSurvey.read` | 1, 6 |
| `relief/ReliefHooks.java` (relief) | Add `sacked(server, town, stolen)`; `InvasionManager.end` calls it on LOST | 4 |
| Realm glue (CK3 lane) | Hand `SiegeRaised` to `raids/siege/` and take `SiegeOutcome` back | 5 |
| `assets/exile_legends/lang/en_us.json` (another session) | No step needed yet. The herald's role words are Chronicle data, not lang keys | — |

## 8. Gap list (2026-12-05)

Checked against the code for Ian's "Round out base defense and rts components" (2026-12-05). The whole loop, with the
Command Post's side, is in [command-post-rts.md](command-post-rts.md) §12.

| Phase | State on 2026-12-05 | Issue |
| --- | --- | --- |
| 0. The muster reads the walls | Reachable; GameTests unrun | #1929 |
| 1. Roles act, bands share them | Reachable; `RoleGameTest` unrun; bombards not built | #1906 closed, #1913 |
| 2. Pieces that answer roles | Coping, listening drum, bound chest and alarm bell reachable; pitch arrows, storm lens, damper, spotter's glass doc | #1907, #556 |
| 3. Weak points layer | Reachable. **Landed 2026-12-05:** a Core turret with nothing to fire no longer counts as a gun (`WallSurvey.armed`), the §3 gap "the survey counts a turret with no ammo" | #1908 closed, #1924 |
| 4. Aftermath | Doc | #1909 |
| 5. On-screen siege | Doc; waits on the CK3 lane's `SiegeRaised` hand-over | #1910 |
| 6. Biters and robots | **Landed 2026-12-05:** every nightly band, biters included, musters on the side its roles pull hardest toward (`Approach.weakest`, `raids/defence/BandMuster`), and its horn and end move the town's alarm. **Landed 2026-12-09**, unbuilt: robots and menders share one repair list through Core `api/RepairCrews`: a mender leaves a ghost promised to a robot, and promises the ghost of a gap it takes so no robot is sent (`RobotRepairsGameTest`, `MenderGameTest.aGapAnotherCrewTookIsLeftToIt`) | #1911 |
| 7. Killing grounds and lures | **Landed 2026-12-09**, unbuilt: `Front.traps` (barbed wire blocks and claymores in `#exile_legends:traps` on the walk in) lowers the fighters' pull (`WeakPoints.PER_TRAP`, half a gun); a bell rung by hand, a player's arrow or wire lures an invasion's next wave after the first to its side (`Alarms.ring(.., lure)`, `Defences.Lure`, `InvasionMuster.lure`); JUnit `KillingGroundTest`, `InvasionMusterTest`. Nightly bands don't heed lures | #1912 |
| 8. War engines and crews | Doc | #1913 |

`RaidManager` is over the 600-line limit; the band changes live in `BandMuster` and the split is #2308.
