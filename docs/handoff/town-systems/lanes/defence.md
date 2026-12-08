# Lane: Defence (invasions, raids, turrets, the Command Post, squads)

Part of the [town-systems master plan](../README.md). Open issues: [../inventory/defence.md](../inventory/defence.md) (generated).
Design docs: `docs/invasions-and-defense.md` (trust it over stale issue bodies), `docs/invasions-and-command.md`,
`docs/plans/command-post-rts.md`, `docs/plans/tower-defence-deepening.md`, `docs/ammo-and-turrets.md`.
Brief written 2026-12-07 from the code and issues; anything marked *unverified* is inferred.

## State today

Words used below: **Reachable** = compiled and in play. **Compiled** = compiled but no GameTest run. **Written** =
not compiled. **Doc** = designed only. Most of the lane is written; very little has been checked in game.

| Piece | Where | State |
|---|---|---|
| Invasions (six rosters) | Legends `raids/invasion/` (`InvasionManager` 480 lines, `InvasionSpawner`, `InvasionMuster`, `InvasionLeader`, `InvasionToll`, `TargetBlocks`) | Reachable. Only the Hollowed Muster has been playtested (#421). `InvasionGameTest`, `InvasionLeaderGameTest` and `InvasionTollGameTest` not run |
| Nightly bands | Legends `raids/RaidManager` (527 lines), `RaidDirector`, `RaidForce`, `Eruption(s)`, `Dread*`; `raids/defence/BandMuster` (cd19cf6a) | Reachable, not checked in game |
| Raider roles on any mob | Legends `raids/roles/` (`RaiderRoles`, `MarchGoal`, `ClimbGoal`, `SapGoal`, `ThiefGoal`, `ArsonGoal`, `BreachGoal`, `VolleyGoal`) | Compiled, JUnit `AssaultTest`; `RoleGameTest` not run (#1938); no bombard goal |
| Pure rules | `libs/exile-rules/.../rules/defence/` (`RaidRole`, `Front`, `EdgeWalk`, `WeakPoints`, `Approach`, `Muster`, `Assault`, `Readiness`, `Listening`) and `rules/command/` (`Alarm`, `GuardPosts`, `WallPlan`, `Squads`, `SquadUpkeep`, `Volley`, `ShieldWall`, `DrawnFormation`) | JUnit tests exist; the docs say they passed when run outside Gradle. No invasion file uses the `muster` block yet |
| Wall survey and post hook | Legends `raids/defence/WallSurvey`, `CommandDefence`, `DefenceHooks` | `WallSurveyGameTest`, `PostSurveyGameTest` and `DefenceAnswersGameTest` not run |
| Turrets | Core `defense/` (`TurretBlock`, `TurretBlockEntity.Settings`, `Launcher`, `ArrowLauncher`, `CannonFireControl`, `CoinLauncher`, `BarbedCopingBlock`, `ListeningDrum*`) | Arrow, coin and CBC fire-control turrets Reachable; gun turret Doc (#478); trap mode Doc (#1197); `CoinTurretGameTest` fails (#1763) |
| Command Post | Command `post/` (`CommandPostBlock`, `Alarms`, `AlarmBook`, `AlarmBellBlock`, `Battles`, `Defences`, `Planning`, `Posts`, `Readout`, `TownReadout`, `Zoning`, `Sessions`, `PostRules`) | The view, fog, territory, orders, roles and squads are Reachable. Alarm, prep list, plan table, turret cards and battle report are Compiled with GameTests unrun. Guard posts (`Posts`, 12cb4515, #1923): written; whether a build has caught it since is *unverified* |
| Orders and squads | Command `order/` (`OrderKind`, `Orders`, `OrderGoal`, `Combat`, `Lookout`, `Sight`), `squad/` (`SquadData`, `Payday`, `SquadTowns`, `SquadEdits`, `SquadSync`) | Reachable; `SquadGameTest` state *unverified* |
| Roles | Command `role/` (`Roles`, `RoleGoal`, `PlanBook`, `GapBook`, `DamageLedger`, `Repairs`), `role/work/` (`Hauler`, `Mender`, `Guard`) | Reachable |
| Doc only | aftermath (#1909), on-screen sieges (#1910), killing grounds and lures (#1912), bombards (#1913), plan pieces with states (#1921), town page (#753), pitch arrows / sky sight / damper / spotter's glass (#556), rosters 2-13 (#557) | Doc |

## Open issues in order (foundational and riskiest first)

| Order | Issue | What | Size | Waits on | Kind |
|---|---|---|---|---|---|
| 1 | #1938 | Run `RoleGameTest`, tune March/Climb/Sap/Thief goals. If roles don't work on modded mobs, #1912 and #1946 shrink | M | game slot | verify |
| 2 | #1763 | Coin turret GameTest draws no coin | S | none | code/verify |
| 3 | #555 | Umbrella: shared roles, `when`/`target` leftovers (thunder, day, stores, loudest, players), standard-bearer, sack. Body is stale | L | none | code |
| 4 | #1909 | Aftermath: standard-bearer, war banner, sack into relief, bigger repeats (Ian ranked 3rd, 2026-12-05) | M | overlaps #555/#557 | code |
| 5 | #1912 | Killing grounds (`Front.traps`) and lures (Ian ranked 2nd) | M | none | code |
| 6 | #1921 | Plan pieces with states: doors, stairs, fences, tagged block entities (Ian ranked 4th; riskiest Command item) | M | none | code |
| 7 | #1946 | Listening drum answers sappers in `Readiness`; sea walls, floors and sorties read instead of "?" (item 1 landed) | M | none | code |
| 8 | #1911 | Robots and menders share one repair list (band half landed; #1336 closed, so unblocked) | S | none | code |
| 9 | #556 | Pitch arrows, sky sight (was storm lens), damper, spotter's glass | M | #555 | code |
| 10 | #478 | Gun turret over Iron's Arms | S | gunsmithing branch merging | code |
| 11 | #1166 | Leaders for the Gleaning elder and the Eclipse elite; GameTests for the Wildfire and the Stackfed | M | #557, #2287 | code |
| 12 | #557 | Rosters 2-13, war banners, Wallwright, defector | L | each roster's mobs | code |
| 13 | #2287 | Eclipse (Act 8) and Act 9 rosters as data | S | #2182/#2288 mobs (*unverified*) | code |
| 14 | #1913 | Bombard role and crewed guns | L | #555 | code |
| 15 | #1910 | Realm sieges played on screen | L | the realm lane's `SiegeRaised` hand-over | code |
| 16 | #523 | Fog shattered on rough ground; do leaves block sight? | M | Ian's call on leaves | code+Ian |
| 17 | #524 | Paper-map edge, sphere vs column, grown territory | M | #29; `SettlementData` owner | Ian/code |
| 18 | #753 | Building view tab / town page (C6) | M | none (read-only) | code |
| 19 | #1926 | Trade orders from the post | S | a `TownTrade` read API (economy lane) | code |
| 20 | #1197 | Trap mode for the turret core | M | none | code |
| 21 | #1694 | Beasts at lairs, raids near players | L | #1421 closed | code |
| 22 | #1173 | Charge cells as a third ammo kind | S after verdict | Ian | Ian |
| 23 | #1328 | MineTorio biters vs built floors (in the folk/MineTorio area; Ian's call on which floors keep them out) | S | Ian | Ian |

## Sub-lanes that can run at once

| Sub-lane | Owns | Issues | Contracts not to change alone |
|---|---|---|---|
| **D-A Raider behaviour and invasions** (Legends) | `raids/roles/`, `raids/invasion/`, `data/*/legends/invasions/*.json`, a new `raids/siege/` | #1938, #555, #1909, #557, #1166, #2287, #1913 (bombard half), #1910 | `RaidRole` enum (append only), `InvasionDefinition` JSON fields, `RaiderRoles.onDig` (the listening drum listens to it) |
| **D-B Survey and readiness rules** | `rules/defence/` (`Front`, `WeakPoints`, `Approach`, `Readiness`), Legends `raids/defence/` (`WallSurvey`, `CommandDefence`, `BandMuster`) | #1912, #1946, #1911 | The `Front` record and `Defences.Survey` (Command `post/Defences`): Legends fills them, Command's `client/DefenceLayer` and `PrepList` read them. Change both sides together |
| **D-C Command Post client and plans** | `role/PlanBook`, `role/work/Mender`, `client/PlanTool`, `post/Planning`, a new `rules/command/Facing`, `client/FogOfWar`, `logic/Territory`, a new `client/TownPage` | #1921, #523, #524, #753, #1926 | `OrderKind` ordinals (append only; saved on mobs), the `AlarmBook` save format |
| **D-D Turrets and ammo** (Core) | Core `defense/`, `exile-rules` `Turrets`/`Ammo` | #478, #1763, #556, #1197, #1173 | `Launcher`, `TurretBlockEntity.Settings` (read by Command `compat/CoreTurrets`, `client/TurretCard`), the tags `#exile_legends:defence_turrets`, `exile_core:turret_depots`, `exile_core:turret_feeders` |

D-C shares `role/work/*`, `post/Zoning` and `client/LayerBar` with the districts lane (#2440-#2467). Take turns on them, never two sessions at once. #1921 and #1911 both touch `Mender`/`Repairs`, so run them one after the other.

## Seams

- **Commons (towns)**: Command imports `world/SettlementData`, `TownspersonEntity`, `town/TownGround` (the column territory), `town/Duties.guardsWanted` (guard posts), `town/Employment`, `room/RoomType` (the `COMMAND_POST` room), `world/Payroll` and `economy/Coins` (squad wages). The adapters are `compat/CommonsPosts`, `CommonsTowns`, `CommonsRoles` and `CommonsTownView`. #1925 and #524 need edits in `SettlementData`: coordinate with the settlements lane, which owns it.
- **Generated settlements (new, 7914b780)**: every steading, hamlet and hub founded by `role/growth/SettlementFounding` is an ordinary Commons town. Raids and invasions should find them with no extra work. Check this in #2697's boot.
- **Core**: `compat/CoreStores` (wraps `ExileServices.stockpiles()`), `CoreTurrets`, `CoreWork`, `CoreCrews`, and Core `defense/ListeningDrums.watched` (#1946).
- **Relief and pace**: `InvasionManager` (around line 353) only calls `pace.hurt(a.town, PaceHooks.SACKED)`. `relief/ReliefHooks` has `strike(server, town, Disaster, size)` but no `sacked(...)`; #1909 adds it.
- **Realms and sim**: `rules/realm/step/Siege.java` and `rules/realm/event/RealmEvent` (`SiegeRaised`, `SiegeOutcome`) mirror the Rust in `libs/exile-sim/rules/src/realm/step/siege.rs` and `event.rs`. No mod code consumes `SiegeRaised` yet (#1910). Agree the hand-over with the realm lane.
- **Economy**: `economy/trade/TownTrade` has no read API yet (#1926).
- **Factions**: Legends `factions/CommandUnits` enlists recruits as Command units.

## Ian's open calls

- #523: whether leaves block sight (part of its done-when).
- #524: whether held paper maps draw the edge; sphere vs column (the issue leans column, in Commons); towns growing (#29).
- #1173: charge cells (powered gear was cut on 28 Nov).
- #558: which glyph verbs spell turrets may run (moved out of this lane's list; magic-meets-industry).
- command-post-rts §9 call 1: where templates come from (default (c), catalogue first). Calls 2, 3 and 5 stand at their defaults, not confirmed.
- #1328: whether any built floor keeps biters out, or only concrete.
- tower-defence call 4: the bound chest and "sky sight" renames are defaults, not confirmed (the bound chest shipped under that name).

## Gotchas

- The bodies of #555, #556 and #557 are stale. They list the Core portcullis, the lure bell and "strongbox", which were cut or renamed (bound chest); they use `once_per_flag` where the doc now says `first_on`; and they link the old `friendsgiving-mc-27` repo. Trust `docs/invasions-and-defense.md`.
- #2287 says Ian struck Storm nights, but the roster table still lists Storm Night (row 6) and its storm lens. Check before building the sky sight.
- #1911 and #1694 waited on #1336 and #1421, which are both closed.
- Most done-whens here are GameTests: verify items are blocked until Ian asks for a build (no Gradle by default, AGENTS.md).
- Keep files under 600 lines: `RaidManager` is at 527 and `InvasionManager` at 480. New logic goes in new classes, as `BandMuster` did.
- Legends depends on Command at compile time (`CommandDefence` imports `exile_command.post.Alarms`/`Defences`), guarded by `ModList` and a `loaded` flag. Keep the guard.
