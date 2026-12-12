# System: invasions, raids and base defence

Lane doc for the 2026-12-11 "every system to 100%" push. Plan rows: `docs/progression/plan-100.csv`, Kind=System,
Item "Invasions, raids and base defence" (45% when the push began).

## What the system is

- **Nightly bands** (Legends `raids/`): a named leader who escapes, returns and learns a Trick; raid forces drawn by
  the town's air, biomes and act (MineTorio's biters, kobolds).
- **Invasions** (Legends `raids/invasion/`, data in `legends/invasions/*.json`): a herald at dusk, waves from the
  least-ready side, raider roles (breacher, climber, sapper, thief, arsonist, flier, listener, bombard), barred
  leaders, a sack into relief on a loss, a war banner and a harder repeat on a win.
- **Base defence**: walls the muster reads (`WallSurvey`, exile-rules `defence/`), Core turrets and traps, the
  pieces that answer each role (alarm bell, barbed coping, listening drum, bound chest, pitch arrows, spotter's glass,
  damper), the Command Post's side (weak points layer, turret cards, roles, squads), and the heavy layer (Superb
  Warfare, later HBM missile defence).

Design: [invasions-and-defense.md](../invasions-and-defense.md), [invasions-and-command.md](../invasions-and-command.md),
[ammo-and-turrets.md](../ammo-and-turrets.md), [warfare.md](../warfare.md),
[plans/tower-defence-deepening.md](../plans/tower-defence-deepening.md),
[plans/command-post-rts.md](../plans/command-post-rts.md).

Not this lane: bosses (the leaders' boss fights are invasions'; Hollow Star and boss reworks are not), Annal, realm
glue (CK3 lane), townsfolk talk (#3290).

## 100% means

| # | Outcome | Status |
|---|---------|--------|
| 1 | The framework (bands, invasions, roles, wall survey, leaders, aftermath and repeats) is in code and its tests pass | Code on main, not compiled in parts. Waits on Ian's build: the GameTest pass below (#1929, #2489) |
| 2 | Every kept roster is data with its mobs: 13 plus the Drowned Muster, the Wreckers, the Long Toll | Fourteen files on main (backlash, cinder_host, drowned_muster, eclipse, engine_crews, gleaning, hollowed_muster, long_toll, shard_brood, smog_night, starwatch_wakes, storm_night, undermining, wreckers). Left: the Hush, Starfall and Last Musters, the Reach incursions: #557 (Antigravity row). Storm Night keep or strike: Ian, #3325 |
| 3 | Each threat has its one built answer | Alarm bell, coping, drum, bound chest, pitch arrows, spotter's glass on main. Fliers: the turret card's Fliers peg (fitting cut, DESIGN-CALLS "Invasions system lane" 1, #2981 closed). Damper: #2982 (waits on the Hush listeners, #557; Ian's call (a) wait or (b) stand-in drop) |
| 4 | The Command Post side is whole: weak points, turret cards, roles, squads, building view tab, war engines and crews | Built except the building view tab #753 and war engines and crews #1913 (Antigravity rows) |
| 5 | The heavy layer sits beside the turrets with one verb each | Decided: DESIGN-CALLS "Invasions system lane" 2 (HBM's CIWS cut for Superb Warfare's; ABM battery kept for strategic missiles; Core turrets for mobs). Build: #2528 (HBM slice 6) |
| 6 | Realm sieges play on screen and their outcome goes back to the realm | #1910 (Antigravity row; waits on the CK3 lane's `SiegeRaised`) |
| 7 | Structure traps use pack parts, so vanilla redstone parts can leave | #1878 (needs-ian, Antigravity row) |
| 8 | Each invasion is on the Ledger (an advancement for living through it) | Done for every written invasion but Storm Night (ccd10483, 2e0543d4): Undermining, Gleaning, Drowned Muster, Wreckers, Cinder Host, Long Toll, Smog Night, Starwatch Wakes joined Hollowed Muster, Engine Crews, Eclipse. Storm Night waits on #3325; new rosters get one as they land (#557). The stage map (tools/stages/build.py) is not rerun: it would carry other lanes' uncommitted tab edits |
| 9 | Seen in play: a town defended against the Hollowed Muster (bell, portcullis, guards, fed turrets; reload mid-invasion) | Ian's play check, #2489 |
| 10 | Docs current | This lane keeps invasions-and-defense.md, this page and the calls in step |

Honest percentage: about 62% (code and data for most of it on main; nothing here is compiled-and-seen, which is the
last 20%, and the roster and Command Post gaps are Antigravity's).

## The GameTest pass (plan row "Your build")

One pass, every defence test (no build was run by this lane). JUnit first, then one GameTest server per mod:

```
(cd libs/exile-rules && ../../gradlew test --tests '*TurretsTest' --tests '*RoleBudgetTest' --tests '*AlarmTest' \
  --tests '*SquadsTest' --tests '*KillingGroundTest' --tests '*MusterTest' --tests '*FactionStandingTest')
tools/game-slot/build.py :exile-legends:test
./gradlew :exile-core:runGameTestServer        # TurretGameTest (10), TrapGameTest (5), ListeningDrumGameTest (2)
./gradlew :exile-command:runGameTestServer     # Alarm (5), Spotter (2), Mender (6), Role (11), TurretFeed (3), Squad (5)
./gradlew :exile-legends:runGameTestServer     # DefenceAnswers (4), PostSurvey (3), WallSurvey (4), Invasion (9),
                                               # InvasionAftermath (3), InvasionLeader (7), InvasionTarget (5),
                                               # InvasionToll (2), raids RoleGameTest (7), FactionGameTest (3)
./gradlew :exile-frontier:runGameTestServer    # GaleRiderGameTest (3); narrow with EXILE_GAMETEST_BATCHES=gale_rider
./gradlew :exile-compat:runGameTestServer      # RobotRepairsGameTest (1)
```

Core and Frontier carry named batches (`defense_*`, `trap_*`, `gale_rider_*`), so `EXILE_GAMETEST_BATCHES` can narrow
those runs; the Command and Legends defence tests use the default batch, so run those mods whole.

## The play check (plan row "Your call", #2489)

In a dev world after the Tolling Ring: found a town, hang an alarm bell, set Macaw's portcullis on the gate wired to
the bell's switch, post guards, set two arrow turrets with a turret card on Nearest and a hauler feeding them. Wait
for the Hollowed Muster's herald (or `/legends invasion herald exile_legends:hollowed_muster`, then `start`). Check: the herald
names a side and roles; guards run to the bell; the portcullis drops; turrets fire and are refilled; save and reload
mid-invasion and the boss bar, waves and leader resume; a win plants the flag and drops a war banner.

## Progress

- 2026-12-11: this page; calls for #2981 and #2528 recorded in DESIGN-CALLS.md; Storm Night split to #3325 (6543c627).
- 2026-12-11: eight invasion advancements on the Ledger (ccd10483, lang order fixed 2e0543d4); gen.py and walk.py --quiet pass.
