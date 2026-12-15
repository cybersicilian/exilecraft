# GameTest first run: triage by reading, 2026-12-14

Per-test tables from the five reading passes (no test was run by them; the Mac reruns). The run counts and the failing list live in gametest-first-run-2026-12-14.md. Each table says the cause, which side was wrong, the fix and commit, or what a debug run should print.

## For the Mac before the rerun

- Frontier's dev runtime needs Neo Tinkers and Mantle (copy from mods/exile-tinkers/build.gradle: `curse.maven:neotinkers-1809650:9674115`, `curse.maven:neomantle-1809664:9645601`): 29 boss loot tables name `tconstruct:` items and do not parse without them.
- Tinkers' dev runtime gained Create Crafts & Additions for electrum (check it resolves). ChemLib (`curse.maven:chemlib-340666:8234603`) and Alloyed (`maven.modrinth:KUInlTFo:1IDw86D7`) would give the tests real silver and bronze instead of their fallbacks.
- Run exile-core's cart test once with `-PwithAstikor`; it passes without the mod only because it has nothing to check.
- Six test files are edited but not landed, waiting on Ian (land.py flags them as behind main): RegaliaVerbsGameTest, SnareGameTest, InvasionAftermathGameTest, InvasionGameTest, InvasionTollGameTest (Legends), MarketHourGameTest (Commons).
- Harness facts found by several passes: the `empty` template is one air block walled in barriers (ring at x,z +-1, roof at y 2) and cages are never cleared; plots are 6 blocks apart and only the template's own chunk ticks entities; vanilla mock players are creative and are never logged out (a leaked one within 48 blocks makes a boss play its reveal); Commons cancels vanilla villager and golem joins, Legends cancels wandering traders; the test grid lies outside Wilderness's world border. A harness fix for cages and leaked players would remove whole groups of failures.

## core

# w8-core: Exile Core GameTest failures (first run, 2026-12-14)

Nothing here was compiled or run. Commits on local main (not pushed): A = 199e176fa9, B = 56aef09a4d.

| Test | Cause | Wrong side | Fix / what the Mac should check |
|---|---|---|---|
| aLeverOpensADoorDownTheWire, aSideSetToOffTakesNoTrigger, anAndGateLightsOnlyWhileBothInputsAreLit, anActuatedBlockStepsAsideWhileItsWireIsLit | A bare lever emits nothing under the power rule (`#exile_core:needs_power`, SignalNeedsPowerMixin); the tests stood levers on stone | test | Levers stand on a charged cell (Block of Redstone). A |
| aFormedBloomeryChargesPumpsAndTaps | `FormGameTest.handOn` empties the main hand every tick; that was slot 0, where each tapped ingot landed | test | Fake smith holds slot 8. A |
| furnaceBakesAmethystIntoCitrine | Vanilla furnace is retired (#2409) and never ticks; the recipe exists | test | Renamed `aKilnBakesAmethystIntoCitrine`, asks `KilnRecipes.firing`; docs/gemstones.md row. A |
| threeFormsHaveFullTrees | Constant 16; trees are 1 + 3x7 = 22 since #2223 | test | NODES = 22. A |
| commandUndeadTurnsTheWildDead | Likely other tests' undead inside the 16-block reach; not proven | test (harness) | Own batch `exile_command_undead`, reach cleared, waits for ticking chunks; message now prints the count. Mac: if it still fails, the message says how many were turned. A |
| aSongInAFightTrainsPerformance | Bard left at level spawn, no foe in earshot, 0 XP | test | Bard moved beside the foe. A |
| iodineTabletCutsRadiationDoseGain, standingOnItDosesAndScrapingLowersIt | Dose 10 sets the sickness in (exposure cleared, gain 0) and leaves the shared fake player sick | test | Dose 0.1; body cleaned before and after. A |
| nulliumBinUnmakesWithoutFilling | Test used a placed hopper, retired (#959) | test | Waste handed through the item handler. A |
| servoInstallsFramesAndRemoves | `entries()==2` asserted after one of two servos was removed | test | Check moved before the removal. Certain defect; whether it was the failing assert is unconfirmed. A |
| loadedCartCostsCalories | Astikor Carts only on the classpath with `-PwithAstikor` | test | Skips (logs) when the mod is absent. Mac: run once with `-PwithAstikor` to exercise it. A |
| lastPageInscribesPartyOnceAndRoundTrips | Page is SavedData of a GameTest world kept between runs: written by an earlier run, so every later run is a "repeat kill" | test | `LastPage.blank` (package-private, tests only) called first. A |
| nightWorkingsWaitForTheirSky | Core alone has no globe frame, so night = vanilla `isDay()`, which reads `skyDarken` computed once at the top of the tick; stale after `setDayTime` | test | `level.updateSkyBrightness()` after each clock change. A |
| everyLoadedNodeShowsInTheTree | Four nodes named formed-machine ids as icons (no item) | data | Stand-in vanilla icons; check_ids.py rule. Art owed. B |
| followingTheWayfinderFinishesEveryAct | Any-of step whose every way belongs to an unloaded mod can never be met (`landfall/route_food`) | code | EarnedTrigger: any-of with none known is met; walk.py and doc mirrored. B |
| everyVariantHasItsMembersAndTags | `nut_seed` is a Dynamic Trees seed of a Garnished-only family; manifest member lacked `requires` | data | `"requires": "garnished"`. B |
| studiesAdvanceStagesAndReveals | Zombie page alone carried stages 1..5; docs and test say 1, 5, 10, 20, 30 | data (agent default) | Hand-written stages removed. B |
| aTownspersonWorksItFromCrateToCrate (BLOCKED) | Not found. Lead: `StationWork.step` finds no order sample on the OUT crate (Worktop display placed and read in the same tick) | open | Mac: log `Worktop.items(level, OUT)` and `WorkCrates.output(...)` right after `Worktop.place`, and the reason behind BLOCKED |
| aPistonPushDropsWhatLiesOnTop | Not found. Paint's piston test passes, so pistons and cells work | open | Mac: which message (did not go on the table / table not moved / N displays left / feather not dropped); if the last, whether `Block.popResource` ran in `WorktopEvents.onPiston` and whether the ItemEntity was removed on join |
| aSplitterDiesIntoTwo, sculkCatalystSpreadsOnAMobDeath | Not found. The only two Core tests that `kill()` a zombie and wait on death effects | open | Mac: after `kill()` print isAlive/health, whether LivingDeathEvent was cancelled and by which listener (many in skills/*), the XP reward and wasExperienceConsumed, and whether the silverfish join was cancelled |
| shiftClickWearsAnAccessory | Not found. Lead: `Vanity.quickMove` may take the chosen item first, or `equip` refuses | open | Mac: print the item chosen, the curio place, and which assertion fails |
| 17 stalls (#3092), donkeyPacksAreNearbyStorage | Harness; run 5 had none | not mine | - |

## frontier-a

# exile-frontier GameTest triage, first half (w8-frontier-a)

Nothing here was compiled or run (wave 8: reading only). Not pushed.
Commits on main: c9ac8f6619, 464060832b, 21e28e81a0 (mine); b027a596b0 (w8-frontier-b) and 56aef09a4d (exile-core agent) fix some of my tests too.

Classes taken (whole, 53 tests): WildFaunaGameTest, MoonFaunaGameTest, MossbackGameTest, MossbackShrineGameTest, ArchonRulesGameTest,
GaitLatchGameTest, BossCoreGameTest, MatriarchGameTest, VigilGameTest, OozeLootGameTest, SelenarchShelfGameTest, KaplanGameTest,
RegentSlagGameTest, TrophyDropGameTest, BossArenaGameTest, DreadQueenGameTest, ConsortGameTest, WardenGameTest,
FrontierWayfinderGameTest, FoundryGameTest, OozeFinisherGameTest, PrismChoirGameTest, PrismChoirRulesGameTest, SourMoonGameTest.

Shared causes
A. Barrier cage. The runner walls each 1-block template in barriers (ring at x,z +-1, y 1..2; 3x3 roof at y 2) and never clears the grid
   (x step 6, row step 7), so earlier tests' cages stand in later tests' ground. Test side.
B. Mock players. Vanilla's mock player is creative, takes no damage as an unmade character, and is never logged out; since
   GameTestMockPlayerMixin (2026-12-13) it also takes scene payloads, so a leaked one within 48 blocks makes any boss's reveal play
   and hold the boss (the "new in run 4" failures). Test side (leaks) and code side (C).
C. Reveal holds the AI. FrontierBoss.isImmobile() is true while revealing, so customServerAiStep does not run; work a boss meant to do
   during its reveal (Kaplan's rise count, the Consort's rim) waited for the reveal's end. Code side.
D. Loot tables naming tconstruct: items do not parse without Neo Tinkers and Mantle on Frontier's dev runtime. Missing jar.
E. Leaked TimeStop zone freezing entities (b's fix in b027a596b0).

| # | test | cause | wrong side | fix / what the Mac should check |
|---|---|---|---|---|
| 1 | aplacedblockcloudsstopsonebeamandgoes (PrismChoir) | A: beam began inside the cage roof | test | 464060832b |
| 2 | lanetearsoutvines (Mossback) | lane had no floor to sow on | test | 464060832b |
| 3,5,24,30,40,43,47,48,49,52,54,67 | WildFauna (12) | A (beast smothered in the roof: 1 damage each 10 ticks breaks bends, swells, the plate blow) and B (prey could not be hurt) | test | c9ac8f6619. If 43 warder still fails: print hurt()'s return, plate taken, getMaxHealth() |
| 65 | canyonleaperspringsontoitsmark | leap landed 35% short (ground friction on the first tick not counted) | code | c9ac8f6619 (LeapArc; a Python arc check reproduced the logged miss) |
| 8,31,51 | MoonFauna marelurker, ringhorn, moonram | A and B | test | c9ac8f6619 |
| 12,41 | shardskipper, dustskipper | leap 35% short | code | c9ac8f6619 |
| 20 | airleechdrinksuntilstruck | B; one doubt left | test | c9ac8f6619. If still failing print leech.getTarget() right after setTarget(host) |
| 4,36,45 | MossbackShrine cog, crank, vines | A: leftover cages on the shrine floor; the dug hole was not air | test | 464060832b |
| 6 | withnobodyintheroomhegoeshomeandheals (Archon) | same-batch tests' players stood in his 32-block room | test | 21e28e81a0 (batch of its own) |
| 38 | hollowtakesabrokenpatternagain (Archon) | NOT FOUND. Code matches docs/bosses/22-archon.md | ? | print at the retake (about tick 93): p.isAlive() and health, archon.toZero(), count(), whether takeOf ran; TimeStop.stopped(archon) |
| 7 | hobbleholdsitsstride (GaitLatch) | NOT FOUND, one lead: Gait counts a tick "moved" above 0.00316 blocks, Stride.pause() above 0.0001; the hobble's 15th travel value (0.00241 x scale) can read as still, leaving one tick of margin under the latch | ? | log per tick: gameTime mod 26, displacement, input z, onGround, windingUp() |
| 9,44 | slagregentdropsemberandcinderite, refightpaysonlytherepeattable (BossCore) | D | missing jar | add Neo Tinkers + Mantle to Frontier's dev runtime as exile-tinkers/build.gradle has them (b reports the lines) |
| 13 | thefirstkillpaysmore (OozeLoot) | D | missing jar | same |
| 17 | thetollinghammerheadgoestomeleefighters (TrophyDrop) | D (asserts tconstruct:hammer_head); and its mock player leaked (B) | missing jar; test | leak fixed 21e28e81a0; needs the jars to pass |
| 10 | snappedstrandlaysaridge (Matriarch) | lay() stacked a second ridge on the first in each column, so a line down met the upper one | code | 21e28e81a0 |
| 58 | snappinganypegfreeshergrip | checked on the tick the peg snapped; BossFinisher.free() breaks the hold on her next tick | test | 21e28e81a0 (looks 3 ticks on) |
| 11 | thedeadignoreblowsriseandgoupwiththeshot (Vigil) | A: the pew (1,2,1) is the cage roof; station() refuses a colliding place | test | 21e28e81a0 |
| 14 | fightblockcrumblesonitstime (Selenarch) | the ram leaves an empty Shelf after 300 ticks (doc line 60); the test waited 402 with nobody there | test | 21e28e81a0 (an invulnerable survival player stands on the Shelf) |
| 15 | thekilnburnsabayskeysuntilitsfiresarebeatenout (Kaplan) | A: the two fire cells on the Span's middle line are ring blocks of cages two and three rows on (exactly 2 of 6) | test | 21e28e81a0 (the air over the bays is cleared) |
| 22,25 | atrespasseronthedaisturnshim, apulledkeyishammeredback (Kaplan, new in run 4) | B + C: a leaked mock player watched his reveal (255 ticks), and his rise count only began after it: past the 400-tick timeout | code and tests | 21e28e81a0 (rise counted in aiStep; leaks closed) |
| 46 | thehoistreturnsafallenplayer | TestPlayer.teleportTo(x,y,z) did nothing | test helper | b027a596b0 (b) |
| 16 | slagburnsonlythosestandinginit (RegentSlag) | A: the pig's cell (1,2,1) is the cage roof, so the slag lay a block over it | test | 21e28e81a0 |
| 18 | keeperpastitsleashwalkshomeandheals (BossArena, new in run 4) | NOT FOUND by reading; pullHome heals at ticks 20 and 40 if the Keeper ticks. Likely E | ? | b027a596b0 may fix it. Else print far.tickCount, TimeStop.stopped(far), far.heat().state() at tick 45 |
| 19 | asetblockthrowsthehorseandstoneonlystopsit (DreadQueen) | A: leftover cage roofs lie at the riders' feet on the hall floor; a horse pulls up at any block that is not a set one. Not proven for the exact lane | test | 21e28e81a0 (air over the floor cleared). If still failing print ahead()'s answer each tick and the block it met |
| 21 | therimrisesthegapglazesandallofitgoesback (Consort, new in run 4) | B + C: rim.raise ran only after the reveal; with no watcher it rose on the very tick checked | code | 21e28e81a0 |
| 69 | nobodyfallstothevoid | caught() uses the short teleportTo, which a TestPlayer dropped (and C) | test helper; code | b027a596b0 (b) and 21e28e81a0 |
| 23 | thetriplelancealwaysleavesaclearpatch (Warden) | The promise cannot always be kept. A Python port reproduces run 28 as the first of 8 failing runs in 500. Finer search fixes 4; in runs 28 and 225 the four marks alone leave no 2x2 patch | Ian's decision | no change. What does the Triple Lance do when the player's own Sound Marks leave no patch (ignore marks, hold the volley, smaller patch)? Port: /tmp/claude-0/fan/work-w8-frontier-a/lance.py |
| 26 | everyactnodeshowsinthetree | Core's tree nodes with a machine as icon | data (exile-core) | 56aef09a4d (exile-core agent) |
| 28 | followingthewayfinderopensactsonetothree | route_food waits on nodes not loaded without Tinkers/Hexalia | code (exile-core) | 56aef09a4d (exile-core agent) |
| 27 | archivistwakeskeeperwhosedeathopensdescent (Foundry) | Core's campfires burn down in 2 minutes; the hall is under spawn, so its 5 fires were out long before | code | 21e28e81a0 (the Foundry tends its hall's fires while the Keeper lives; agent default) |
| 29 | subsumeholdsthespentandanucleusblowspitsthemout (OozeFinisher) | NOT FOUND. Checked ring, spent line, cooldowns, canFinish, line of sight past the cages | ? | each 5 ticks print every term of BossFinisher.candidate() for the player, and state/readyAt |
| 32 | aburstrollpassesthroughabeam (PrismChoirRules) | A | test | 464060832b |
| 33,34 | anoctavepartlyreturned..., anoctavewhollyreturned... | NOT FOUND; the cascade needs about 49 Choir ticks and got fewer. Likely E | ? | b027a596b0 may fix. Else print choir.tickCount, TimeStop.stopped(choir), belfry.inner().size(), octave out/cascade at check |
| 35 | thepushedpacktriesdoors (SourMoon) | vanilla GroundPathNavigation.canOpenDoors() returns canPassDoors (true for all); triesDoors() returned early for every shardling | code and test | 21e28e81a0 |

## frontier-b

# w8-frontier-b: exile-frontier GameTest failures, second half

Source: `docs/handoff/gametest-first-run-2026-12-14.md`, "### exile-frontier", lines 36 to 69, less the classes whose
first listed test is in lines 1 to 35 (those are w8-frontier-a's, whole).

Classes taken (13, 16 tests): ThrumChamberGameTest, OrrerySyzygyGameTest, OozeGroundGameTest, OrreryVaneGameTest,
TollingRingGameTest, EscapementGameTest (2), LeviathanGameTest (2), aether/KeeperGameTest, DissonantDropsGameTest,
BossWreckGameTest, ConcordGameTest, GaleRiderGameTest, RegentLeapGameTest, VohrGameTest.

Left to w8-frontier-a (18 tests of lines 36 to 69): MossbackShrine (36, 45), ArchonRules (38), WildFauna (40, 43, 47,
48, 49, 52, 54, 65, 67), MoonFauna (41, 51), BossCore (44), Kaplan (46), Matriarch (58), Consort (69).

Everything landed in one commit, **b027a596b0** (on main, not pushed). Nothing was compiled or run.

| # | Test | Cause | Wrong side | Fix, or what the Mac should check |
|---|---|---|---|---|
| 37 | `fanspareshoneyandcurtain` | The queen stands at relative (1, 1, 1), a corner of the barrier cage the runner puts round the 1-block template. She is 2 wide, so she rests on the structure block and stays inside the barrier; `ThrumAttacks.shielded` clips from her feet + 0.6, which starts inside a barrier, so everyone is "shielded" and the wind pushes nobody. | test | `chamberQueen` opens the cage (`Arena.open`, -1..1, y 1..2). b027a596b0 |
| 39 | `syzygystrikesonlyinsideitslane` | The Orrery's AI returns at once when no thunderstorm is over it (it climbs away and is gone in 100 ticks), so `OrrerySyzygy.tick` never ran and `charging()` never ended. Also the "before" count was taken once the charge was over, and the discharge lands earlier in that same tick, so the strike would already have been counted. The syzygy clock also runs only with a target. | test | Summons thunder through `Sky` (levels set at once under vanilla weather), clears it at the end, waits for a target, records "before" only while charging. b027a596b0 |
| 42 | `thefarrimisinthefight` | `ArenaSeal.tick` opens the seal again when no player is inside its radius. The check falls due at once (`tickCount` 0), and the only near player stood 20 out from a 16-block curtain. | test | A third player stands on the rim (14 out), inside the curtain round the pool and outside one round the Regent; the far player's asserts are unchanged. b027a596b0 |
| 50 | `brokenvanehasnolance` (new in run 4) | The Orrery is spawned at relative (3, 12, 3) with no chunk forcing. When the run's origin is within 3 blocks of a chunk edge it stands in an unforced chunk, never ticks and never poses. This is the origin-dependent flake `OrreryRingsGameTest` already documents (#2090). | test | All three vane tests go through `Arena.whenLoaded`. b027a596b0 |
| 53 | `lastloosebellfallingstartsthefalter` | **Not found by reading.** By the code the falter should start two ticks after the bells are killed: the Ring ticks before its bells, sees the dead bells still ringing on the first tick, and sees none on the second. | unknown | See "Debug asks" below. No change made. |
| 55 | `stoppedtimehangsanarrowandletsitfly` (new in run 4) | The arrow at relative (1, 4, 1) is outside the template's forced chunk when the origin is on a chunk's last column or row; it never ticks, so it "did not fly on". The earlier asserts pass on a frozen arrow. Separately, a failed run left its 200-tick stop up for the tests after it. | test, plus a real gap in `TimeStop` | Test waits with `Arena.whenLoaded`; both Escapement stop tests release and discard at `TestEnd`; `TimeStop.stopped` drops a stop whose owner has left the level. b027a596b0 |
| 56 | `thecoilsgapclosesasitgoes` | `inGap` used `<=`, so with the gap closed (half 0) the bearing dead on its middle (180) still counted as in the gap. | code | `LeviathanLoose.inGap` compares strictly. b027a596b0 |
| 57 | `alousecrustsabaresegmentover` | The worm's spine path is laid on its first tick. Before it, a broken plate's place is the world origin, millions of blocks away, so `barePlateNear` finds nothing. The test ran in the spawn tick. | test | Waits until the spine is laid, then runs the same asserts; the worm is discarded at `TestEnd`. b027a596b0 |
| 59 | `thekeeperoftidestakesnothinginwater` | The flood pours only over a floor and only into replaceable cells. The Keeper stood at (1, 2, 1) over thin air inside the cage, so no water was placed. | test | Lays a 7 x 7 stone floor, opens the cage over it, takes the floor up at the end. b027a596b0 |
| 60 | `eachbosspaysitsmodifieronlyindissonant` | **Missing jar in the dev run.** 29 Frontier boss loot tables name `tconstruct:modifier_crystal`; Frontier's `build.gradle` puts neither Neo Tinkers nor Neo Mantle on the dev runtime. A table with an unknown item fails to parse, so the whole table is missing and the boss drops nothing. | build (dev runtime) | Not changed (Gradle cannot be resolved here). See "Missing jar" below. |
| 61 | `thewindingkeyclicksfivetimesandsweepsonce` | The arbor shuts on a block tick `DialKeyholeBlock.LOOK` = 100 ticks after opening; the test waits 102 ticks under the default 100-tick timeout. | test | `timeoutTicks = LOOK + 60`, and the chunk is force-loaded so the block tick comes. b027a596b0 |
| 62 | `craterbreaksbygradeandawipemendsit` | Not debris: (2, 1, 3) is the test's own forge stone, which the second crater should have broken. Forge stone is in `minecraft:wither_immune`, so it is `#boss_proof`, and `BossWreck.breaks` refused boss-proof blocks before looking at the grade's own floor tag. `RegentWreck.FLOOR` could never cut the forge floor. | code | A block in the grade's `also` tag breaks even when boss-proof; `docs/bosses/wreck-and-passives.md` rule 5 says so. b027a596b0 |
| 63 | `thecallyokesthreeenginesunderonebar` | `musterWake` holds each engine's summon clip as a wind-up, so the worm was itself "winding" and `mayStart` lets an engine through its own wind-up. | test | Drops all three engines' blows before reading the rule. b027a596b0 |
| 64 | `ridertellsthenstoops` | Vanilla's mock player reads as creative and takes no harm as an unmade character (w8-frontier-a's finding; `docs/handoff/gotchas.md`). The prey also stood inside the cage's upper course. | test | `MockPlayers.join` / `leave`; the cage's upper course is opened. b027a596b0 |
| 66 | `walkingoutoftheringissafe` | `ServerPlayer.teleportTo(x, y, z)` goes through the connection, and a FakePlayer's handler drops it: the player never left the ring. | test harness | `TestPlayers.TestPlayer` overrides the three-argument teleport (records it and moves the player). b027a596b0 |
| 68 | `vohrstringbranchesonthedodge` | **Not found by reading.** `watch.moves` is empty at timeout: she never opened a string. Her setup is the same as `vohrNeverStrikesALonePartnerTwice`, which passes and also opens with the sweep. | unknown | See "Debug asks" below. No change made. |

Fixed by reading: 13. Missing jar: 1 (#60). Not found: 2 (#53, #68).

## Missing jar: Tinkers' Construct in Frontier's dev run

`mods/exile-frontier/build.gradle` needs what `mods/exile-tinkers/build.gradle` has, as dev runtime only:

- the CurseMaven repository (`https://cursemaven.com`, group `curse.maven`, `exclusiveContent`);
- `localRuntime "curse.maven:neotinkers-1809650:9674115"` and `localRuntime "curse.maven:neomantle-1809664:9645601"`
  (the file ids are `neotinkers_file` / `neomantle_file` in `mods/exile-tinkers/gradle.properties`).

The crystals carry `exile_tinkers:` modifier ids only as NBT text, so Exile Tinkers itself is not needed for the tables
to parse. Confirm in the run 4 log: "Couldn't parse data file" for `exile_frontier:entities/tolling_ring` and the other
28. This probably also explains w8-frontier-a's `slagregentdropsemberandcinderite`, `refightpaysonlytherepeattable` and
`thetollinghammerheadgoestomeleefighters` (told to them). Tables: arc_tyrant, archon, broken_chord, concord_engine,
crane_foreman, crucible_wyrm, dread_lich, dread_queen, ender_dragon, escapement, first_voice, foundry_keeper,
gale_orrery, gleam_consort, hundredcar, iron_harrier, kaplan, keeper_of_suns, keeper_of_the_meridian, keeper_of_tides,
keeper_of_winds, prism_choir, remembered_fall, sapper_leviathan, slag_regent, the_wither, tolling_ring, vohr_ym_terat,
warden.

## Debug asks

**#53 `lastloosebellfallingstartsthefalter`.** Checked: `TollingRingResonance.tick` (falters when `wereRinging &&
!ringing && phase >= 2 && !hour`); `sorties.loose()` has no alive filter, so killed bells still count for one tick;
entity tick order (Ring before its bells); no hit-stop at the Breaking; a bell's death does nothing to the Ring; the
Last Hour needs 15% health. One weak point: `wereRinging` is only set if the Ring's AI step sees the bells ringing at
least once, so if that step is skipped on the tick after the kill (a hit-stop from a drop or swoop that connected, or
bells ticking before the Ring) the falter never comes. On the Mac, log each tick from the kill for 5 ticks:
`ring.stopped()`, `ring.phase()`, `ring.hourState()`, `sorties.loose().size()`, and whether each bell `isRemoved()`.
If the step is being skipped, the fix is in the code: mark the bells as ringing when `spawnLoose` runs.

**#68 `vohrstringbranchesonthedodge`.** Checked: `VohrCombos` openers (a front partner at 3.5 gets the sweep in both
tests), `can`, `BossCombo.open`, `VohrAttacks.tick` and `sweep`. Nothing differs from the passing lone test before the
first link. Likely environmental (her target switched to a nearer leftover player, or `her.busy()` held). On the Mac,
log every 20 ticks: `her.getTarget()`, `her.busy()` (`windingUp()`, `unpaidTicks()`), `combos.read(player)` and the
result of `director().admit` in `sweep`.

## Notes for the rerun

- #39 now runs the Orrery's real fight under thunder for the first time; if it fails, the message says which step.
- #42, #57, #59, #63 and #64 changed what the test sets up, not what it asserts.
- The `TestPlayer.teleportTo(x, y, z)` fix also reaches `KaplanGameTest:233` (w8-frontier-a's
  `thehoistreturnsafallenplayer`) and `town/ArrivalGameTest:53`.
- The `TimeStop` change may clear some of the six "new in run 4" failures in other classes, if a failed Escapement test
  had left a stop up beside them.

## legends

# w8-legends triage (exile-legends 35, exile-commons 14). Nothing compiled, nothing run.

Commits on main (local, not pushed): 7e8b8bc074 (Legends code), f92ead07dc (Legends tests), 84ba36f51d (Commons tests).
NOT LANDED (edited in the working copy; land.py refuses them as "behind main" because the fix removes old lines, and
`--behind-ok` was denied to this agent): Legends RegaliaVerbsGameTest, SnareGameTest, InvasionAftermathGameTest,
InvasionGameTest, InvasionTollGameTest; Commons MarketHourGameTest. Each file's only commit on main is 10c5234114
(12 Dec), so no other session's lines are dropped.

## exile-legends

| Test | Cause (by reading) | Wrong side | Fix / commit, or what the Mac should check |
|---|---|---|---|
| acryptsdeadrise..., bothroadsend..., acryptthatgainsagrave..., thegateopens... (4 delve) | no delves dimension in a GameTest server | harness | 85f066f37 read: logic right. Caveat: javac 21 names the inner lambda `lambda$create$0` and the outer `$1`; the mixin targets `lambda$create$1` with a DataLoadContext local. Later runs loaded with defaultRequire 1 and no crash, so it probably applies. If "no delves dimension" persists, try `lambda$create$0`. |
| aloudtollcallsthelongtollanditswavesclimb (8 not 5) | wave scaled for 2 watching players (other tests' logged-in players within 128): 5 x 1.5 = 8 | test | expects InvasionPlan.count for the watchers; own batch, ticking ground, cleanup. NOT LANDED (InvasionTollGameTest) |
| arepeatafterawincomesbiggerandfirewarded (8 not 5) | same: count(4,2)=6, grown one step = 8 | test | same. NOT LANDED (InvasionAftermathGameTest) |
| amusterfoughttotheendiswon (still under way) | the one global InvasionData.active shared with concurrent invasion tests; count assumed one player | test | own batch, player-scaled count, cleanup. NOT LANDED (InvasionGameTest) |
| wreckerscomeashorealongthewholeshore | sea and booms left by the neighbouring sea tests 6 blocks off | test | own batches, blocks put back. NOT LANDED (InvasionGameTest) |
| siegeheraldsplantsstandardandreportsoutcome | muster ground 48 out not ticking | test | f92ead07dc |
| alisteningdrummarksthestretchithears | drum signs in on onLoad, the tick after placement | test | f92ead07dc |
| bombardstandsoffcallsguardandfiresshell | probable, not proven: husk takes a player as target (BombardGoal.canUse wants none), husks may stand in a non-ticking chunk, floor overlaps the next plot | test | f92ead07dc (own batch, ticking, no target goals). If it still fails print bombard.getTarget(), distance, shell count |
| arunningmachineisloud | not found | ? | print which assertion, InvasionTargets.hum result, motor speed |
| goodsinariddenchestboat... (995 v 1000), ashortpurse..., aladentraveller... | not found. All three read as "nothing was charged" (Purse.free true, or a live pass). One real defect fixed: the shared FakePlayer stayed in the boat | ? | f92ead07dc (hygiene only; the boat test now asserts the mount). Print p.getAbilities().instabuild, p.getVehicle(), Carried.goods(p), post.passes, the failing assertion |
| asnareholdsatownspersonbutnotamonster | vanilla villager's join is cancelled by Commons VillagerConversion | test | townsperson instead. NOT LANDED (SnareGameTest) |
| amemberlaysasnareatitsfeet | (1,2,1) is a barrier wall cell | test | NOT LANDED (SnareGameTest) |
| athiefpassesaboundchestby, athiefdropswhatittookwhenkilled | not found; hazards: floor overlaps next plot, other tests' stores within 16, husk targets players | ? | print m.getTarget(), m.getMainHandItem(), husk position each second |
| acellmeetsbynightandtellsakneeler | not found (Commons day-plan leash; residents at barrier cell 1,2,1) | ? | print the failing message |
| theeldergoes..., theeldercannotblink..., thestackfed..., aleadercarriesitsbar..., aleaderpulledpastitsleash... | InvasionManager.onJoin cancelled the fresh leader (its run is not the active one) | code | 7e8b8bc074; elder tests also got a floor, emptied foreign stores, a roof (f92ead07dc) |
| rosterloadsandlivinglairspawnsnamedbeastwithhistory (0 beasts) | beast in a non-ticking chunk of the plot is hidden from the query | test | f92ead07dc |
| atakenhuntspawnsafreshquarryandpaysbyact | test grid is outside the Wilderness world border; place() skips points outside it; biome read differently | test | f92ead07dc |
| chalice, crown, idol, book regalia (4) | FakePlayer bearer not in world, villagers cancelled; code named only AbstractVillager/IronGolem | both | code 7e8b8bc074; test NOT LANDED (RegaliaVerbsGameTest) |
| astonenamesbothlands | sign cell (1,2,0) is a barrier | test | f92ead07dc |
| adeepcampkeepsalastingtrader | MerchantCircuits.onJoin cancelled the camp's trader | code | 7e8b8bc074 |
| aburnttownreadsasitsdelve, afallentownsrecordisrewritten | not analysed | ? | print the failing assertion |

## exile-commons

| Test | Cause | Wrong side | Fix / check |
|---|---|---|---|
| breakingayardcartistheft, drawingayardcartoffthetownsgroundistheft, leadingatownscowoffitsgroundisrustling, atollwritistakenorseenthrough | a town with no residents is LAWLESS (Law.charter), so the crime counts for nothing | test | 84ba36f51d (one resident). The writ test's link to this cause is by reading Heat.of |
| takingfromtownstockpileyard..., takingfromownstockpileisnothing | first yard post at (1,2,1), a barrier | test | 84ba36f51d |
| scriptgreetingsmatchspeakerandcontext | flag put into a detached tag; line reworded to "sour nights" (eb7e15a183) | test | 84ba36f51d |
| withnohallthemarkethourisspentathome | FolkDay.spot (Ian, 2026-12-10): bedless folk keep the hour on a ring 4-12 blocks from home | test | NOT LANDED (MarketHourGameTest) |
| anunhappytownspersonmovestothehappiertown | hazard: destination 20 blocks east does not tick entities; not proven the cause | test | 84ba36f51d; if still failing print body.migrationTown() and nearby towns |
| aforgedpaperisshownatthestop, goodsatownisshortof..., animportisdearer..., akeeplevelchanges..., onlysettlersandvillagesfoundtowns | not analysed | ? | print failing messages |

## tinkers

# exile-tinkers: the 28 failing GameTests of the first run (2026-12-14)

Nothing here was compiled or run (no Gradle, no Tinkers jar on this machine). "Side" is which was wrong.

| # | Test | Cause | Side | Fix, or what the Mac should check |
|---|------|-------|------|-----------------------------------|
| 1 | benchseatsringwithgeminaccessorypool | `exile_tinkers:set_gem` held a bare `ItemStack`, which has no equals/hashCode; NeoForge refuses such a component value | code | New record `jewel/SetGem` (equals by `ItemStack.matches`, hash by `hashItemAndComponents`); `Jewelry.SET_GEM`, `SettingFitter`, `JewelBuild`, `JewelPlans` use it. 66fc84540c |
| 2 | outcomesapplyandlockirreversibly | `Hollowing.writeAffixes` built Apotheosis' `ItemAffixes` by a reflection guess that found nothing, so strip/overcap wrote nothing | code | Uses `ItemAffixes.EMPTY.toBuilder()`, `put`, `build`, `AffixHelper.setAffixes` (the calls `ArtifactAdapter` already compiles with). 66fc84540c |
| 3 | theviserepairsmodifiesswapsandnames | Tinkers' part swap spends the old part; our doc and test say it comes off into the smith's hands | code | `vise/StationWork.work` hands back each swapped-out part (`cameOff`). 66fc84540c |
| 4 | abrokensmelterycontrollerkeepsitsmetal | The controller kept its `inventory` in the item while Mantle also spills the slots on break: 2 drops, and a dupe | code (data) + test | `keeps_state/pack.json`: `inventory` is `spilled` for `tconstruct:smeltery` and `tconstruct:foundry`. Test now wants one controller (with its tank) plus the one raw iron, and the slots empty on re-placing. Agent default, Ian may overrule (the other reading: stop the spill, carry the slots). 66fc84540c + 9bc8fdc7d4 |
| 5 | abrokenfoundrycontrollerkeepsitsmetal | as 4 | as 4 | as 4 |
| 6 | twojobsshowasrowsandoneheadtakesthehandsheatsandblows | `SmithyRun.hearth` heated one tick at a time through `Heat.set`, which drops heat under 60 C; one tick from 20 C gives 33 C, so the piece started cold again every tick and never warmed | code | Hearth writes the heat component itself. 66fc84540c. Not checked: that the blow count then matches (`struck == blows`) |
| 7 | anvilandheatgates | #2677: the first cold blow is knocked back, the second lands and cracks; the test wanted the crack on the first | test (stale) | Test follows #2677. 9bc8fdc7d4 |
| 8 | visesetsandpriesgems | #2677: the first pry below Gemcutting 20 only warns | test (stale) | Test pries twice. 9bc8fdc7d4 |
| 9 | wetrawhidewearsslower | The pick's iron head rusts in the water (ToolCorrosion, #982) and doubles the wear: 44 | test | Flint head. 9bc8fdc7d4 |
| 10 | bydaylightturnswiththesun | `setDayTime` does not move the sky brightness the gem reads | test | `updateSkyBrightness()` after each change; time put back. 9bc8fdc7d4 |
| 11 | stormcallcallslightning | `setWeatherParameters` does not set the levels `isThundering` reads at once | test | Sets rain and thunder level, resets after. 9bc8fdc7d4 |
| 12 | copperfoldedwithsilvershowsitsrings | No `#c:ingots/silver` on the mod's dev run: the pack's silver is ChemLib's (and IE's, restored 2026-12-13), neither on this runtime | test / env | Uses the tag's first item when filled, else gold (the mokume row folds copper with silver or gold). 9bc8fdc7d4 |
| 13 | everynewgemloads | 14 of the 56 gem files carry `neoforge:conditions`: 13 `spell/*` need Iron's Spellbooks, `single/autunite` needs Alex's Caves; neither is on the dev run | test / env | Test counts what the loaded mods allow. 9bc8fdc7d4 |
| 14 | ironrustswetunlessoiledandbronzeresists | `tconstruct:bronze` only loads with `#c:ingots/bronze` filled (Alloyed, not on the dev run) | test / env | Uses `tconstruct:amethyst_bronze` always, plain bronze when the tag is filled. 9bc8fdc7d4 |
| 15 | resonanceneedselectrum | `tconstruct:electrum` only loads with `#c:ingots/electrum` filled | env | `build.gradle`: Create Crafts & Additions 1.7.2 (the pack's pin) on `localRuntime`. 66fc84540c. Check that it resolves and loads |
| 16 | electrumcarriesresonanceandsilverwards | as 15 | env | as 15 |
| 17 | foundringcarriestwoaccessoryaffixes | The test's base was a gold nugget: not an accessory, and Apotheosis keeps only affixes that fit the item's loot category (inferred, not read from the jar) | test | Bases are our `Jewelry.RING` / `CIRCLET`, asserted to have a loot category. 9bc8fdc7d4 |
| 18 | foundcrowncarriescommonpassiveaffix | as 17 (golden helmet) | test | as 17 |
| 19 | fullbonesetfoolsskeletonsuntilhit | The wearer was a pig, which has no attack-damage attribute; no exile code reads it there | test | Wearer is a husk. 9bc8fdc7d4. If it still fails, the stack trace names the reader; an unguarded reader would also trip on any attacker without the attribute in play |
| 20 | araisedplatedshieldstopsablast | Probably: a Tinkers tool is only "in use" for the modifier its right click started (persistent data `tconstruct:active_modifier`); the pig never clicks, so use time is 0 and `isBlocking` is false. From memory of Tinkers' source, not read | test | Test writes the blocking modifier as active before the pig raises it; message now prints use time, ticks left and ticks lived. 9bc8fdc7d4 |
| 21 | ragingarmorhitsharderwhenhurt | 4.375 seen, 4.25 wanted. Not found: something adds about 0.125, or the plain blow isn't what the test assumed | unknown | Test now measures a plain blow on a control pig and wants `plain * factor`; message prints plain, factor, health. 9bc8fdc7d4 |
| 22 | anunhushedkillisheard | Not found. No exile handler cancels the death vibration; core's `sculkcatalystspreadsonamobdeath` fails too, so likely one cause | unknown | `probe()` now prints the death cry's frequency, `#vibrations` membership, whether a `VanillaGameEvent` is cancelled on the bus, and whether the chunks tick. 9bc8fdc7d4 |
| 23 | ahushedkillsendsnovibration | as 22 (its control kill is not heard) | unknown | as 22 |
| 24 | mountwardshieldsmountandrider | `startRiding` returned false. Core's mount handlers read; none plainly cancels | unknown | Message prints whether `EntityMountEvent` is cancelled, horse alive and in the level. 9bc8fdc7d4 |
| 25 | starforgeliftsonetrophymodifierandrefusessecond | A plain vise took a Gale Brass bow limb on a sword. Which fitter or station recipe matched can't be told without the Tinkers jar and loaded recipes | unknown | Message names the fitter class and the station recipes that take it (`StationWork.takers`, new). 66fc84540c + 9bc8fdc7d4 |
| 26 | rawcoppermeltsandcastsapickhead | Nothing melted in 1600 ticks; core's own crucible test (same table, same fire) passes. Not found. Suspects: the 1x1x1 `empty` template lets a neighbouring test build over the crucible; rain left on by the storm test dousing the fire | unknown | Message prints whether the crucible charged is still the one in the world, its charge and melt share, the block under it, `heated`, rain. 9bc8fdc7d4 |
| 27 | aknifefromtheslotflies | `throwOne` returned true but no `ThrownTool` is within 4 blocks. Not found | unknown | Message lists every `ThrownTool` in the level with position and owner, and where the thrower stands. 9bc8fdc7d4 |
| 28 | agelcutslimedoesnotsplit | Not found: the `MobSplitEvent` cancel reads right. The box is 8 blocks round the origin, so it may count the killed slime itself (if the kill was absorbed) or another test's | unknown | Message lists each slime found (type, size, the killed one or not, ticks lived) and the killed slime's health and death time. 9bc8fdc7d4 |

## Shared notes

- The `empty` template is one block (1x1x1). Tests build and spawn up to 4 blocks outside it, so only the origin's
  chunk is forced; a mob in the next chunk does not tick, and neighbouring tests (6 blocks apart) can overlap. Worth
  ruling out for 20, 22-24, 26-28: the new messages print ticks lived where it matters.
- Data components without equals/hashCode: in exile-tinkers only `set_gem` (fixed). Not audited in the other mods:
  components typed `Block` (`MATERIAL`, `FACADE_PAINT`), `Holder<Item>` (`HEAD`), `Holder<DyeKind>` (`KIND`) are fine
  by identity, but the plain classes (State, Story, Relic, Genome and the like) were not read.
- Dev runtime of exile-tinkers lacks ChemLib (silver ingot: `curse.maven:chemlib-340666:8234603`) and Alloyed (bronze:
  `maven.modrinth:KUInlTFo:1IDw86D7`); adding them would let 12 and 14 test the pack's own metals.

## Reading pass 6: exile-core and exile-commons (2026-12-15)

The 6 Core and 8 Commons failures of "Reruns, pass 4". Nothing here was compiled or run. Commits on local main (not
pushed): Core `e4c94236b4`, Commons `4fa2922638`. Every change is to a test's setup, the shared test helper or data;
no assertion was loosened and no test skipped.

### exile-core

| Test | Cause | What changed | Confidence |
|---|---|---|---|
| warmSpringWarmsTheSnowBesideIt ("chunk is still loading") | A chunk ticks entities only once the 5 x 5 chunks round it are whole. `Arena.forceLoad` loaded the forced chunks on the main thread but left that ring to worker threads, and a GameTest server never waits between ticks (#3092), so a tick timeout is no measure of wall-clock loading. This test paints 33 blocks square, the widest box any test asks for (3 x 3 forced chunks, a 7 x 7 ring) | Helper: `Arena.forceLoad` now loads the ring on the main thread too, so only main-thread bookkeeping is left (a tick or two). `whenLoaded`'s message lists every waiting chunk with forced / ring n of 25 whole / blocks tick / entities loaded, and the ticks waited. Applies to every `Arena.forceLoad`, `whenLoaded` and `claim` caller in every mod | Medium-high: the mechanism is certain, that it was this run's cause is by elimination. If it fails again the message says which part is missing |
| aBuiltShellOpensARoomWithItsPorts ("4 refused, 0 in the room's chest") | The chest rule: `ChestItemsOnlyMixin` / `StorageRules.refuses` turn any placeable block away from an items-only container, and the test put cobblestone through the port into a vanilla chest | Test: iron ingots through the port, at the stockpile read and at the item_out step | High |
| coffinRestWantsADarkBedByDay ("the roof's shadow reaches the bed") | The test built a roof and four walls but no floor. The bed's cell (1,2,1) is a corner of the runner's barrier roof with the cage's barrier wall under it; barriers pass sky light, so light came in from the open ground beside the plot and the cell read about 12, never 0 | Test: a stone floor under the room; the message prints the sky light | High |
| loggingHusbandryAndFarmingWaveThreePerks ("Wheat beside carrots...") | Wheat and carrots were set over air. Setting the carrots sends the wheat a shape update, it cannot survive (`BushBlock.updateShape`) and breaks, and the carrots go the same way | Test: farmland under both, and both asserted present before `hasCompanion` is asked | High |
| everyLoadedNodeShowsInTheTree (`spellcraft/blood_cauldron`) | The icon `irons_spellbooks:blood_cauldron` is a block with no item (the ledger lists it as a block), so NeoForge loads the node with no display | Data: icon is `exile_core:cauldron` (tab source and the generated advancement); `tools/advancements/ids.py` lists the id as block-only so `check_ids.py` refuses it as an icon. See the note below on the node's criterion | High |
| shiftClickWearsAnAccessory ("the accessory is worn in the column") | The test picked its accessory with `CuriosApi.isStackValid`, which says yes for the `curio` pool to any item valid in any of the wearer's slot types; the pool's real slot refuses what `CuriosPool.fits` refuses (#2918). So it picked something like a hod's or quiver's item, no slot of a bare player's column took it, and the shift-click sent it to the bag | Test: the accessory is the first item a slot of the column itself takes (`Slot.mayPlace`); the messages name the item, the column and where it went | Medium-high (the item picked was not printed by the old test) |

Follow-up, not a test failure: `spellcraft/blood_cauldron` is earned by a `place` hint on `irons_spellbooks:blood_cauldron`.
If Iron's makes that block by filling a cauldron (no item, never placed by hand), the node can never be earned. Needs
the jar or a look in play; a `look` hint on the block would do if so.

### exile-commons

| Test | Cause | What changed | Confidence |
|---|---|---|---|
| takingFromTownStockpileYardWithWitnessReportsTheftAndMarksItem, takingFromOwnStockpileIsNothing ("could not rope...") | `Ropes.ropeYard` needs four free posts five blocks apart; plots are six apart, so the post at (5,2,1) is the next plot's barrier wall. Past that, the tests would still have failed: one `put` of 3 cobblestone into one cell sets a single block and hands 2 back, and a lone cobblestone block broken bare-handed drops nothing (only a pile gives one into the hand) | Test: the yard is roped on a stone floor four blocks above the plot, after `Arena.whenLoaded` on its ground; the cell is filled until it is a pile of 3 and that is checked; each failure message says what stood at the posts, what came to hand, the mark, the owner, and whether the witness sees the thief | High for the roping; medium for the rest of the path (the theft code under it, #3338, has never run) |
| leadingATownsCowOffItsGroundIsRustling ("...one leashed out of town is the player's") | Towns are never unfounded and every Commons test founds one at its own plot, so `town.center.east(RADIUS + 16)` is inside the ground of a town founded three or more plots east. `Rustling.leashed` asks `townAt`, so the "out of town" cow became that town's | Test: `moveOut` walks east until `townAt` is empty (both rustling tests); the message says whose each cow is | High |
| aGuardStopsAWantedPlayer (new in pass 4) | The guard stands at z+8 from the template, in the next chunk whenever the plot's z is 8 or more into its chunk, and only chunks holding a running test's template tick entities. Seven tests were added, the grid moved, and this plot now lies where nothing south of it ticks. The watch code itself was not changed by the crime wave | Test: `Arena.whenLoaded` on the scene's ground before the scene is built; the failure message prints the guard's and the player's whole state | Medium: not proven it was this and not something in the guard's look; the new message settles it |
| aForgedPaperIsShownAtTheStop ("...was not offered") | `Challenge.options` returns nothing for a stop that is claimed but not opened; the test asked before `Challenge.open` | Test: the stop is opened right after it is claimed (and before a paper is in the pack, so the stop's search finds nothing) | High |
| aCellsBedGivesAShivAndItsLockGivesAnEscapeArtistAtDawn (new in pass 4; "at the first dawn the lock gives") | The test simulated the next dawn with `sinceDay = Watch.day(level) - 1`. A GameTest world is in day 0, so that is -1, which `Jail.slip` reads as "not stamped" and stamps with today | Test: the overworld's clock is moved a day on for the check and put back in a `finally`; the message prints the days and the level | High |
| goodsATownIsShortOfBuyMoreAcrossTheCounter ("32c short, 32c with plenty") | `MarketBuyer.townTake` calls `TownStock.refresh`, which raises the books to what the stores on the town's ground hold and never lowers them. A town's ground covers every plot, so `setStock("grain", 0)` was raised again by grain other shop tests sold into their chests, and both quotes fell to the traveller's price | Test: a batch of its own and every store on its ground emptied of grain first (the #2917 pattern of the sold-out shop test); the message prints books, target, base value, price level, treasury, whether the customer stands in this town and what its stores have room for | Medium: depends on another test's grain being there first; the message names the cause if it is something else (a target of 0, no room in the stores) |
| onlySettlersAndVillagesFoundTowns ("a lone villager should keep its post...") | The lone villager is converted at a post 112 blocks east, seven chunks from the template, which nothing loads. `addFreshEntity` succeeds, but the body sits in a hidden entity section, so `level.getEntity` returns null and `homeIs` reads `spawnPending` (false) | Test: `Arena.whenLoaded` on the post's chunk first; the message says where the body is and what its home is | High |

Harness facts this pass adds: a town's ground (96 blocks) covers the whole test grid and towns are never unfounded
(`SettlementData.forget` exists; few tests call it), so anything that asks `townAt`, the stores on a town's ground or
"out of town" sees the other tests' towns and chests. `GameTestServer` never waits between ticks, so a tick timeout
cannot stand in for time. The world's day is 0.

## Reading pass 6: exile-frontier (2026-12-15)

The 20 Frontier failures of "Reruns, pass 4". Nothing here was compiled or run. Commit on local main (not pushed):
`b12613fa1b`. No assertion was loosened and no test skipped.

One harness fact found on the way, which bears on how every mod's failures are read: a failed `thenExecute` fails the
test but does not stop the sequence. The steps after it run on in the same tick until one of them waits, each new
failure writes over the last, and the message reported is the last one. A `thenWaitUntil` that an earlier failure
happens to satisfy lets the chain reach a later step, so a reported message can come one or two steps after the real
failure (the Watchlamp row below).

| Test | Cause | What changed | Confidence |
|---|---|---|---|
| weaponsStopAtTheLine, aFallAtTheLineEndsThePhase, aBayFallsAfterItsLastKey, bothFeetsBayIsAFall, oneFootsBayBringsHimLow (Kaplan, #1942) | With nobody watching, the reveal has length 0. `KaplanEntity.onReveal` then set `riseIn` to 1, so for one tick he was not revealing and still kneeling, and each test's `thenWaitUntil(!revealing())` let it act in that tick: weapons and bays were read on a kneeling Kaplan ("he is KNEEL", "crack 0") | Code: `onReveal` rises at once when the reveal has no length | High |
| theKilnBurnsABaysKeysUntilItsFiresAreBeatenOut ("no fire at ...") | Not found by reading: the kiln lists six fires and sets them in the same tick the test reads them. Checked vanilla fire placement and survival, the Core, Frontier and Wilderness mixins, `KaplanChar`, `KeepFires` | Debug: the message lists every fire cell (offset, the block in it and under it, whether fire can stand there, rain) and the test's origin | Debug only |
| jetLandsWhereThePlayerStood, globFireGoesOutAfterAReload (Regent) | The Regent is spawned at (1,2,1), a block off the one-block template. Only the template's own chunk ticks entities, so on a plot at a chunk's last column or row it never ticked or landed | Test: the chunks round it are held for the test (`ChunkHold`), timeouts 120 to 220 for the chunks to start; messages print tick count, on ground, chunk ticking, origin | Medium-high (fits both messages; the plot's place in its chunk was not printed) |
| withNobodyInTheRoomHeGoesHomeAndHeals (Archon) | Most likely the same chunk hazard: the Archon stands at (1,2,1) and does not tick. The other reading is a player from another plot inside his 32-block room | Test: chunks held; the message prints his tick count, revealing, chunk ticking and the players he counts in the room | Medium |
| hobbleHoldsItsStride ("still 12 ticks into its hobble") | A shattered shin makes the Keeper reel for `Limbs.REEL` = 24 ticks, holding its ground, which is longer than the 13-tick latch; the watch began on the shatter tick, while the gait still read as moving from the walk before | Test: the watch begins once the reel is over and it has walked again; messages print winding up, on ground, forward input | High |
| cogBouncesToTheWall ("it bounced 1 times") | The test flicked the cog 3.5 blocks nearer the wall than a real toss starts. Worked through the projectile's tick arithmetic: first bounce 8.1 blocks from the flick, the second at 15.0; the wall's face was 14 away | Test: flicked from 0.5 off the centre, as the engine does; the message prints where it stopped and where the wall is | High (arithmetic done by hand in Python, not in the game) |
| crankWakesItFromTheMound ("the mound was never heaped") | Block-entity tickers do not run outside the world border (`LevelChunk.isTicking`), and the test grid lies outside Exile Wilderness's border, so the plinth never ticked | Test: outside the border the test ticks the plinth itself; the message prints the block at home, border, block ticking, players near | Medium-high |
| theTollingHammerHeadGoesToMeleeFighters, eachBossPaysItsModifierOnlyInDissonant (tolling_ring) | `loot_table/entities/tolling_ring.json` uses the loot function `exile_tinkers:random_part`. Exile Tinkers is not on Frontier's dev runtime (Neo Tinkers and Mantle only), so the whole table fails to parse and drops nothing | Debug: both messages print what rolled and whether the function is registered. The fix is a call (below) | High on the cause |
| airLeechDrinksUntilStruck ("hummed 14 ticks") | `DrifterLatch.tick` counted the hum's first tick down in the tick the hum began | Code: the tick that starts the hum returns before the countdown | High |
| everyActNodeShowsInTheTree (`tolling_ring/casting`) | Icon and criterion named `tconstruct:casting_table`, which is a recipe type, not an item | Data: `tconstruct:seared_table` and `seared_basin` in the tab source and the generated advancement | High |
| anOctavePartlyReturnedLeavesBellsThatSolo, anOctaveWhollyReturnedStunsTheHeart ("0 did") | The octave's bell zones were made with share 0. `BossParts.shatter` does nothing for a zone that is not breakable, so no bell ever burst | Code: the bell zones carry a scripted share (10, as Kaplan's script-only zones do). The Archon's shell zone had the same fault and is fixed too (no test was failing on it) | High |
| lastLooseBellFallingStartsTheFalter | Not found by reading: by the code the falter starts two Ring ticks after the kill. The weak point is `wereRinging`, set only when the Ring's AI step has seen the bells ringing | Debug: the message carries a four-tick trace after the kill (phase, hour state, stopped, revealing, winding up, faltering, each bell's state) | Debug only |
| watchlampCountStartsOverWhenStruckOrBlind ("its last count ran 0 ticks", #3486) | The reported message is not the first failure. 0 ticks means the fix was already over when the last wait began, which the step before asserts against: that step failed first (the count after the blow, or the ten ticks behind the wall), the wait passed at once and the last step wrote over the message. Why the fix ended is not found by reading: the 8-point blow takes 8 of the lamp zone's 20 and does not break it | Test: the last wait holds until the wall step has passed, so the first failure stands; the wall step asserts on each tick; every message prints count, over, the lamp's health, cold, still, lamp level, broken, line of sight, the prey's state, chunk ticking | Debug only |

**Call for Ian: the Tolling Ring's hammer head needs Exile Tinkers.** Frontier's loot (the Ring's table, and the
ziggurat chests of bands 6 to 9 and the apex) names `exile_tinkers:random_part`, but Frontier neither requires Exile
Tinkers nor has it in its dev runtime, so those tables are empty in Frontier's own run. Options: **add Exile Tinkers
and the mods it requires (Apotheosis, Apothic Attributes, Placebo) to Frontier's dev runtime (default)**; move the
two tests to Exile Tinkers' run; or have Exile Tinkers ship those pools.

Follow-ups: other boss tests that spawn at (1,2,1) without a chunk hold share the Regent's hazard; other rigs may have
share-0 zones that a script shatters; `tools/stages` outputs still name `tconstruct:casting_table` until regenerated.

## Reading pass 6: exile-legends, exile-tinkers and exile-command (2026-12-15)

Read only: nothing here was compiled or run. Commits on local main, not pushed: Command 6797d49282, Core f03f416f16
(BorderTicks, MobBudgets), Legends b0b473575c, Tinkers c00506e46c. Lists read: rerun pass 4 for Legends (13) and Tinkers
(11), pass 3 for Command (18). "Setup" means the test's setup was invalid by a harness fact; the assertion is kept.

Harness facts found in this pass, for every mod's tests:

- **No block entity ticks past the world border.** `LevelChunk` ticks a block entity only inside the border, and the grid
  lies past the border Wilderness sets. On a runtime that carries Wilderness (Tinkers, Legends, Command, Frontier) a
  crucible never melts, a sculk sensor takes nothing, a Create motor never starts, a formed machine's master never
  runs. Entities, scheduled ticks and random ticks go on. `exile_core.gametest.BorderTicks.keep(helper, pos...)` ticks the
  block entity at a position with its block's own ticker while the border leaves it out.
- **NeoForge's `FakePlayer` never rides and never ticks.** `startRiding` returns false whatever is asked, and `tick()` is
  empty, so nothing that runs on `PlayerTickEvent` (techniques, once-a-second perks) happens for one. A mock player's
  connection is not ticked either: `helper.onEachTick(player::doTick)` does it (as `CrimeItemsGameTest`).
- **The GameTest world is kept between runs** unless the mod's build wipes it (Frontier did, #1022; Legends does now).
  Saved data a test writes (a delve quest's road, a slain beast) fails the same test on the next run. Tinkers' and
  Command's builds do not wipe theirs.
- **`MobBudgets` resets a hostile mob the tick after it joins**: its max health (keeping its share) and a factor on what
  it deals. A health number or a blow measured in the join tick is not what holds a tick later.
- A thrown tool a player lets go joins the level on the throw technique's release mark (#1457), not in the tick of the
  throw.

### exile-legends

| Test | Cause | What changed | Confidence |
| --- | --- | --- | --- |
| aPosterIsHeldAskedAboutAndItsLeaderBroughtInAlive (1362 for 1200) | The rule is right and the test's sum was wrong. `Posters.pay` pays kill and capture alike through `BountyRules.pays`, which raises each hunter's share by their `bounty_coin` bonus (Posters' own doc; DESIGN-CALLS "Bounty Hunting's poster verbs": alive doubles the bounty from the treasury). The test trains its hunter to 45, a bonus of 0.135, and 1200 x 1.135 = 1362 | Test: expects `BountyRules.pays(BountyRules.posted(escapes, true), bonus, treasury)` and still asserts the doubling on its own | High |
| aBurntTownReadsAsItsDelve ("an ancient ruin's lights are out") | Code. `DelveRuins.column` starts at the MOTION_BLOCKING top of a column, and a torch standing in the open blocks nothing, so it was never visited: street torches, lanterns, carpets and crops on top of a column survived every ruin | Code: the fragile things between the WORLD_SURFACE top and the motion-blocking top are wrecked too (grass and flowers are left) | High |
| aFallenTownsRecordIsRewritten ("after its spell it may be settled again") | Code. `DelveFallen.record` kept the day of the fall as `max(1, day)`; the test's town falls on its day 0, so 30 days on it had 29 behind it and was still shut. `fallen()` asks for the key, so day 0 needs no clamp | Code: the day is kept as it is | High |
| bothRoadsEndWithTheirDeeds ("rest road completes") | Setup. The world is kept between runs and `DelveQuestData` is saved with it: from the second run on `DelveQuests.start` handed back the first run's quest, its road already taken | Test: the two sites' quests are forgotten before and after; message names the quest on the books. Build: Legends' GameTest world is wiped before each run, as Frontier's | High |
| rosterLoadsAndLivingLairSpawnsNamedBeastWithHistory ("on-screen beast raid should spawn the raiding beast") | Setup, same root: the raider the test kills is written to the saved slain list, so the next run's raid spawns nothing | Test: its three beasts are taken off the slain list first and the raider again at the end (`DelveData.forgetSlain`, new) | High |
| goodsInARiddenChestBoatPayAsLooseGoodsDo ("the traveller rides the boat") | Setup. `FakePlayer.startRiding` always returns false | Test: this test's traveller is a logged-in mock player, logged out at the end | High |
| aLadenTravellerPaysTheShareAndTheBoomLifts ("a tolled boom stands down"), aShortPurseLeavesTheBoomDown | Setup. A post set down between no lands reads a free road and lifts its boom; a law fixed after that leaves the boom to the post's next look (at most 5 ticks on), which the tests did not wait for and which never comes past the border | Code: the scan's body is `TollPostEntity.look`; test helper takes one look after the law is fixed | High |
| aRunningMachineIsLoud | Setup. Past the border the creative motor and the shaft never tick, so nothing turns | Test: `BorderTicks.keep` on both; message names the motor, the shaft and the border | Medium |
| aLeaderCarriesItsBarAndGivesGraceAfterABigHit ("a player in grace takes no hit") | Setup. Grace starts when a fifth of the player's health lands; by tick 11 the leader's blows carry its role's budget factor, so 0.4 of health thrown could land as less than a fifth | Test: the blow is sized by the budget factor, asserts that a fifth landed, and the messages carry thrown, landed, factor, difficulty | Medium |
| aLeaderPulledPastItsLeashWalksHomeAndHeals ("walking home, it heals") | Setup. The health number is taken in the join tick; the budget then keeps the leader's share of a different maximum, so a lowered maximum left it under that number for good | Test: reads its share of health and asks for half of one heal (a hundredth of the maximum) above the start; message carries health, max, age, rain, distance | Medium |
| aThiefPassesABoundChestBy ("the thief should rob the chest") | Not found. By the code the thief goes to the nearest stocked store that is no strongbox. Suspects: its eight-block lane leaves the ticking chunk, or a neighbouring test's stocked chest is nearer than the crate | Test: the lane is force-loaded; message lists where the thief is, what it holds and every stocked store in reach, nearest first | Low |
| aCryptsDeadRiseAndTheLastGivesKeys ("the strongbox stands in the deepest risen room") | The strongbox is set down only where a delve gear table is loaded, and all six are Tinkers gear behind `mod_loaded: tconstruct`. Legends' runtime does not carry Tinkers, so there is no table and no strongbox. A call for Ian, below | Debug: message carries the room by the rules, the gear tables loaded and whether Tinkers is | High for the cause |

### exile-tinkers

| Test | Cause | What changed | Confidence |
| --- | --- | --- | --- |
| anUnhushedKillIsHeard, aHushedKillSendsNoVibration | Setup. A vibration is picked and delivered by the sensor's block-entity ticker, which never runs past the border (the last pass ruled out frequency, tag, bus and chunks) | Test: `BorderTicks.keep` on the sensor; the probe says whether it is past the border | High |
| rawCopperMeltsAndCastsAPickHead (melt share 0.0) | Setup, same: the crucible melts and the mould cools on their own ticks | Test: `BorderTicks.keep` on both | High |
| twoJobsShowAsRowsAndOneHeadTakesTheHandsHeatsAndBlows ("the first head is not made yet") | Setup, same: the hub runs its jobs on the formed master's tick | Test: `BorderTicks.keepAt` on the master; message carries the job's stage, ticks left, blows | Medium |
| mountWardShieldsMountAndRider ("the wearer mounts") | Setup. `FakePlayer.startRiding` always returns false | Test: a logged-in mock player wears the helmet and mounts; the horse is discarded and the player logged out at the end | High |
| aKnifeFromTheSlotFlies (no thrown tool in the level) | Setup. Core's `ThrowRelease` holds a player's thrown tool back until the throw technique's release mark, and a technique runs on player ticks; a FakePlayer never ticks, so the knife left the slot and never joined | Test: a logged-in mock player ticked each tick; waits for the knife; message carries the running technique | High |
| anEntangledToolSendsItsDropsToItsContainer (1 sent whole, not 2) | Setup. The bound container is a barrel, and Core's chest rule refuses blocks in barrels and chests: cobblestone stayed a drop. The "fill it with dirt" step never filled it for the same reason | Test: raw copper and flint are the two sent whole; cobblestone is expected in the barrel only if `StorageRules` lets it, and must stay a whole drop otherwise; sticks fill it | High |
| starforgeLiftsOneTrophyModifierAndRefusesSecond ("plain vise does not accept cross-archetype trophy") | Setup. A bow limb of any material is an ingredient of Tinkers' Throwing, and the vise lays any station recipe's ingredient (#2559), so the Gale Brass limb lay as a bow limb | Test: the two refusals are asked with the focus crystal trophy, which no station recipe lists; the transfer still uses the limb | Medium |
| aGelcutSlimeDoesNotSplit (killed slime at health 1.0, not removed) | Code, in Core. `MobBudgets` normalised the slime the tick after it joined and floored its health at 1, though it had been killed in its join tick: it stood up again and never reached the split | Code: the dying are skipped in the drain and keep their health in `normalise` | High |
| ragingArmorHitsHarderWhenHurt (4.375 for 4.25) | Not found. `RagingPlate` reads right (one piece, half health, 1.0625). The plate is built of random materials, so something else on it may raise the blow; 4.375 is also exactly the factor at a quarter health | Test: the control blow wears the same plate without Raging, so only the modifier differs (a fault in Raging itself still fails); message carries the plate's materials and modifiers, health before and after | Low |
| theViseRepairsModifiesSwapsAndNames ("the pickaxe is named") | Not found. The book lay and the strike worked, so a fitter registered before Engraving took the book (the worktable's or the station's) | Debug: message names every fitter that takes the book, the station recipes, the custom name and what is in the jaws | Low |

### exile-command (pass 3's 18)

| Test | Cause | What changed | Confidence |
| --- | --- | --- | --- |
| The three workshop raises, the Raise test, the Capture test, the Stamp storehouse ("still going up") and the Stamp smithy ("should stand on flat town ground") | Setup. The sites reach far past the one-block template into chunks that are not loaded or do not tick, and `BuildWork` only places where the level is loaded | Tests: `Arena.forceLoad` over the laid ground; a shared `progress` message (step cursor, ground ready, outstanding, plan book, stores, each builder's status); `StampGameTest.why` names the placement check that refuses | Medium |
| The gun crew test | Setup. Commons cancels the join of an iron golem no player made | Test: the golem is player-made and its join is asserted | High |
| The miner (2), the woodlot peg, the farmer and the mason | Setup. A town with no clock source keeps the local sun over its centre, and at the grid's longitude that is often night, when district work stops | Tests: `RoleGameTest.workingHours(town)` holds the town at mid-morning; messages carry what the worker is doing | Medium |
| The two hauler yard tests | Setup. The yard's barrels refuse blocks (Core's chest rule), and the tests hauled oak logs | Tests: they haul charcoal | High |
| The prep table inlay test | The expectation was out of date: the prep table is a parts tray (Ian, 2026-12-03, #2129), and a tray is never inlaid | Test: for a tray it asserts no upgrade and its places; for a table that is not a tray the old assertion stands | High |
| The planned door | Not found. Suspect: the builder shelters from a neighbouring test's hostile mob | Debug: plan book, store count, builder status | Low |
| The residential free bedroom | Not found. Rooms are found from doors | Debug: free bedrooms, ledger, door and bed halves on the lot, placed rooms | Low |

**Call for Ian: Legends' crypt strongbox needs Tinkers.** The six delve gear tables are Tinkers gear behind a
`mod_loaded` condition, and Legends' dev runtime has no Tinkers, so `DelveRising.strongbox` sets nothing down there and
the last of the dead give keys to nothing. Options: **add Exile Tinkers and what it requires to Legends' dev runtime
(default; the same answer as Frontier's call above)**; or the test asks for the strongbox only when a gear table is
loaded; or the strongbox falls back to a table Legends owns.

**Call for Ian: a trophy bow limb on a plain vise.** It lays, as an ingredient of Throwing. **Default: keep that (#2559:
every station recipe runs at the vise), and the Starforge test asks with a part no recipe lists.** The other way is for
`StationWork.fits` to refuse an ingredient whose recipe cannot apply to the clamped tool.

**Call for Ian: Entangled and blocks.** An Entangled tool bound to a barrel or chest cannot send cobblestone there: the
chest rule refuses blocks, and they stay drops. **Default: keep; bind a crate or a stockpile for blocks.**

**Call for Ian: woodlot logs and yard barrels.** A yard's barrels refuse logs for the same reason. **Default: keep; logs
go to the roped stockpiles.**

**Call for Ian: the prep table's free inlay (#2800, #2802)** can no longer happen, since a tray takes no inlay.
**Default: leave the code, as the 2026-12-03 ruling stands.**

Follow-ups: give Tinkers' and Command's GameTest worlds the same wipe as Frontier's and Legends'; an invasion leader with
a vanilla stand-in gets that mob's role budget the tick after it joins, on top of the leader's own health factor (is
that meant?); `Mender` clears what it carries after `place()` even when nothing was placed, and a builder's put-back of a
block into a barrel is refused by the chest rule; `StationWork.fits` takes an ingredient of a multi-input recipe whatever
the clamped tool; other tests that wait on a block entity's tick or ride or tick a FakePlayer share these causes.

## Reading pass 7: exile-command (2026-12-15)

Read only: nothing here was compiled or run. Commit on local main, not pushed: 19e2b919de. The 14 of rerun pass 5. One building test (the uneven-ground raise, alone
in its batch) was traced through `TownGrowth.work` -> `BuildWork.groundwork` -> `PlanBook` -> `Mender` -> the stores.

**Read the positions in pass 5's messages with x and z negated.** `GameTestHelper.relativePos` turns a position half
round the test's corner when the test is not turned, so "the pit should be dug out at -2, 5, -6" is cell 2, 5, 6 and
"MENDER/FETCHING at 0, 1, -3" is a builder inside its cage at 0, 1, 3. No field worker had left its cage. The messages now
use `RoleGameTest.rel` (position minus corner). The results doc also cuts each message at about 260 characters, which cut
off every builder's status: the messages now lead with what was cut, but the full line from the log is worth pasting.

Shared causes, most to least certain:

1. **A builder's own clearing was recorded as damage (code).** `Mender.takeDown` calls `Level.destroyBlock(pos, false,
   mob)`; `LevelDestroyBlockMixin` hands every such call to `DamageHooks.mobRemoves`, which recorded it in the
   `DamageLedger` unless a player did it. Menders mend before they raise a plan, so the dirt a builder cut from a hill
   was fetched and put back, `groundwork` (planned again each pass from what stands) cut it again, and the site stayed at
   "step 0, ground not ready". Where the stores held no such block the repair stayed pending, and `PlanBook.planPiece`
   refuses a spot with a repair pending: the piece was "skipped" (44 and 167 in pass 5). Pass 6's `forceLoad` let the
   raise tests' builders tick, which is when these loops began and when the wall and turret tests beside them began to
   fail too (their builders are within 48 blocks of those repairs). The same call records a woodcutter's felled log and a
   road's cut bed. Now a unit's own work is never recorded.
2. **The raise tests stood on each other (setup).** A town's land is 96 blocks round its hall and plots are 17 apart.
   The three workshop raises shared the batch `growth_workshop` with six generated-workshop tests: each laid 40 blocks of
   ground, its barrels and its hall over the next one's lot, and the generated workshops were set down in their
   quarters. Each raise now has a batch of its own, and `RaiseGameTest.ownGround` (Workshop, Raise, Residential, Stamp,
   Capture) takes earlier tests' towns off the books (`SettlementData.forget`), strikes their plans and repairs within
   160 blocks, and removes their folk and monsters before the town is founded.
3. **`Stamps.townAt` took the first town on the books whose land held the spot (code)**, not the nearest hall as
   `SettlementData.townAt` does. Both stamp tests and the capture test stamped onto another test's town: the site and
   its work went into that town's book ("no work under way, the site not complete"), or its land ended under the
   footprint ("1 columns off the town's land").
4. **The world was kept between runs** and the plan book never drops a plan nor takes one past 2048 (1524 by pass 5).
   Command's build now wipes its GameTest world as Frontier's and Legends' do.

| Test | Cause | What changed | Confidence |
| --- | --- | --- | --- |
| aTownRaisesAConvertedBuildingOnUnevenGroundWithItsPointsWired ("step 0 of 108, ground not ready, 120 waiting") | Cause 1: the cut hill was mended back from the 64 dirt in the stores, for ever | Code: `DamageHooks.mobRemoves` leaves the town's units out. Test: `ownGround`; `progress` counts the repairs pending by the site | High for the cause |
| aTownLackingAFoodPrepHouse... ("step 0 of 123, ground not ready") | Causes 1 and 2 | As above; a batch of its own | Medium |
| aTownLackingASmithy... (44 skipped, a builder at the next test's site), aTownLackingAKitchen... (167 skipped, the stores lack oak) | Causes 1 and 2: floors refused for the repair pending under them; the kitchen's lot held the next test's barrels and a generated workshop; other tests' builders drew on its barrels | As above | Medium |
| aStampedStorehouseIsRaisedFromBarrelsAndTypedAStorehouse, aCapturedRoomIsStampedAndRaisedAlike ("no work under way, the site not complete") | Cause 3, then cause 1 once the work is on the right book | Code: `Stamps.townAt` takes the nearest hall. Test: `ownGround` | Medium |
| aStampedSmithyAndMillReportTheirFeaturesAndOpenTheTownTier ("1 columns off the town's land") | Cause 3: the land was a town's whose hall stood 96 blocks off | As above | High for this message; the raise after it rests on cause 1 |
| aTownShortABedroomRaisesAHouse... (no free bedroom on its lot, 1 in town) | Not settled. The house reached "complete", so with cause 1 its floor and any piece over cleared ground were skipped; the room ledger also reads every test's building within 96 blocks | Test: `ownGround`; the message leads with the lot's door and bed halves | Low |
| aBuilderRaisesAPlannedWallFromTheStores, aTaggedTurretIsRaisedWithItsBlockEntity (new in pass 5), aPlannedDoorIsRaisedAsBothHalvesFromOneItem | The door's builder was fetching from a store beyond its cage's west wall with its own two doors untouched: it had taken another gap. Repairs come first and reach 48 blocks: cause 1's repairs, and the planks `explosionsInTownAreRecorded` and `litTntInTownIsRecorded` left on the ledger | Code: cause 1. Tests: the two blast tests strike their own damage off; all three messages lead with the builder's gap, book and store (`RoleGoal.describe`, `Mender.toString`) | Medium for wall and turret, low for the door (it failed in pass 3 too) |
| aFarmerSowsGrowsAndHarvestsAFieldIntoTheOutCrate ("has 0", the farmer idle) | Code. The harvest was put in through the crate's block capability, and a Work Crate refuses everything there unless it stands against a station and is chalked "in" (`canPlaceItem` is `touchesStation()`): a field's out crate took nothing and the wheat lay loose | Code: `DistrictStock.output` fills a Work Crate as a station's worker does (`CoreWork.fill`); a pit's and a pasture's out crate with it | High |
| aMinerDigsAPitWithItsRampAndSealsTheWater (cell 2, 5, 6 not dug) | Code. Cells 2,2 to 2,5 were dug, then the town roped its stockpile yard (`TownFixtures`, every 200 ticks, 8 blocks out from the hall at 10,10): the first flat 6 by 6 left had its corner at 2,6, on the pit, and the corner's stick post (a block entity) stood on cell 2,6, which `Mining.diggable` then leaves | Code: neither the yard nor the board is laid on a field, pit, woodlot, pasture or road of the town's | High |
| crewedGunOrderedFromPostFiresAtTarget ("got 0" with the golem a unit in the world) | Not found. What is left of `Orders.issue` is the lookout: the crew not seen from the post, or the target not reached | Debug: the message leads with commandable, crew seen, target reached, the block that stops each ray, and the town land the post is held to | Debug |

**Call for Ian: a mender mends any town's damage within 48 blocks.** Repairs and plans are one book per world and a
builder takes the nearest gap whatever town it is in. In play towns stand farther apart than that. **Default: leave it;**
the other way is to hold a mender to the town it stands in.

Follow-ups: the other growth tests that lay ground past their plot (`growth_cavern_*`, `growth_street_*`, the six
generated workshops still sharing `growth_workshop`) pass today but stand on each other the same way; Tinkers' GameTest
world is still kept between runs; `StockpileService.locate` returns the first store in y, z, x order, not the nearest,
so a builder can walk past its own barrel to a farther one holding the same block.

## Reading pass 7: exile-core, exile-commons, exile-frontier, exile-legends and exile-tinkers (2026-12-15)

Read only: nothing here was compiled or run. Commits on local main, not pushed: c09e0de3c4 (Core), c32daa0791 (Commons),
d8e1b9e1c8 (Frontier), 693ded3b88 (Legends), bf37d674b4 (Tinkers). The 18 of rerun pass 5. Two are code faults (the
bound chest, Burnt on Kaplan's floor); twelve are the test's setup; four carry sharper messages with the cause unproven.

Harness facts found by this pass:

- **`GameTestHelper.relativePos` turns an unturned test's position half round its corner** ((2,2,2) reads (-2,2,-2)).
  Use position minus `absolutePos(BlockPos.ZERO)` (`DefenceAnswersGameTest.offset`, Command's `RoleGameTest.rel`).
- **A mob spawned by the code under test is not persistent.** `helper.spawn` holds its mobs; a child, a summon or a
  split is an ordinary monster, and `Mob.checkDespawn` discards it at once when the nearest player in the whole level
  (a leaked mock player) is over 128 blocks off. Count such mobs in the tick they are born.
- **A ticked player dies at the world border.** The grid lies past Wilderness's border, and a player's own tick
  (`doTick`) takes the border's damage, a fifth of a point per block out. Set `getAbilities().invulnerable`.
- **Position (1,2,1) of the `empty` template can fall in the next chunk**, where no entity ticks. Wait on
  `Arena.whenLoaded` or hold the chunks (`ChunkHold`).
- **Burnt is on Frontier's runtime** (`vanilla_burn`): fire on wood becomes `burnt:` blocks by a plain `setBlock`.
- **Sky light leaves a sealed room cell by cell, off the thread**: `canSeeSky` at one cell says nothing of the others.
- **The basket and the books:** a jobless townsperson keeps a shop while the town's books show goods to spare, and
  `TownStock.refresh` raises the books from every store on the town's ground, other tests' included.

### exile-core

| Test | Cause | What changed | Confidence |
|---|---|---|---|
| aSplitterDiesIntoTwo (got 0) | Setup. `MobTraits.onDeath` reads right; the two silverfish are not persistent and the count came two ticks later, after a leaked far player had them despawn | Test: counted in the tick of the death, each must be alive; message says the splitter's state, traits, difficulty and the nearest player's distance | Medium |
| skyOpeningSweepsGasOut (methane never fills) | Setup. The test waited for the face alone to go dark; another cell of the working still read the sky, which vents the pocket | Test: `dark(h)` waits until no cell of the working reads the sky (all six waits); message lists ventilation, reach, depth and the lit cells | Medium |

### exile-commons

| Test | Cause | What changed | Confidence |
|---|---|---|---|
| aShopkeeperKeepsTheMarketHourInTheHall, withNoHallTheMarketHourIsSpentAtHome, theMarketHourGathersInTheCommercialDistrict, aPostKeeperKeepsTheMarketHourAtTheirPost (leash 12) | Setup. The person at (1,2,1) stood in the next chunk (z a multiple of 16 on the Mac's grid), never ticked, and kept `setHome`'s 12-block leash | Tests: bodies run inside `MarketHourGameTest.onTickingGround` (`Arena.whenLoaded`); messages add the person's state | High |
| aShopkeeperKeepsTheirShopWhileItIsSoldOut | Setup. The jobless check ran with goods on the town's books (other tests' stores), so the basket rule (#2280, #3456) kept the shop | Test: every good on the books and the treasury set to nothing before the jobless check; message prints offers, treasury, books | High |
| aKeepLevelChangesTheNextDaysFlow | Setup, likely. Towns other tests left founded stand earlier in the map and fed the hungry town first | Test: both towns founded 4000 blocks off; the link asserted is the one between them; state in the message | Medium |

### exile-frontier

| Test | Cause | What changed | Confidence |
|---|---|---|---|
| theKilnBurnsABaysKeysUntilItsFiresAreBeatenOut (no fire: burnt:firestarter there) | Code. Burnt swaps vanilla fire on wood for its own blocks with a plain `setBlock`, past the `FireBlock` guard | Code: `KaplanKiln.keptFromBurnt` and `BurntOnKaplansFloorMixin` (`Level.setBlock`, `require = 0`) refuse a `burnt:` block in a live fight's floor, so the kiln's fires stay fires; doc line in 23-kaplan.md | Medium (no Burnt jar to confirm the call it ends in) |
| watchlampCountStartsOverWhenStruckOrBlind (gives up on tick 1) | Setup. `MobBudgets` leaves the Watchlamp 17.2 health, the lens a quarter of that, so the flat 8-point blow broke it and the fix rightly ended ("broken true") | Test: the blow is 0.4 of the lens; asserts cracked, not broken | High |
| hollowTakesABrokenPatternAgain | Not proven. Same hazard as its sibling that passes since its chunk hold: the Archon never ticked | Test: `ChunkHold`, waits for him to tick with the player in the room, keeps the first failure; `ArchonPatterns.stateOf` in the message | Medium |
| halfHealthDrinksItUnder | Not proven; the Regent likely did not tick | Test: `ChunkHold`; message prints ticks, phase and flags | Medium |

### exile-legends

| Test | Cause | What changed | Confidence |
|---|---|---|---|
| aThiefPassesABoundChestBy (path never ends) | Code, in Core. A bound chest is 13 pixels tall with no `isPathfindable`, so the path read it as open floor and the thief walked into its side | Code: `BoundChestBlock.isPathfindable` false; message adds goals, path target and true offset | Medium |
| aThiefDropsWhatItTookWhenKilled | Test fault. The drop was sought round `h.relativePos(thief)`, the mirrored cell | Test: sought within 3 blocks of where the thief stood; first failure kept | High |
| formerSelfNeverDuplicatesPlayerGear ("carries copied weapon") | Setup, no duplication. With Tinkers on the runtime a joining mob's vanilla sword is rebuilt as a Tinkers one (#2503), so the mob no longer held the copy | Test: the copy asserted before the join; after it a `tconstruct` piece when Exile Tinkers is loaded; drop assertions unchanged | High |

### exile-tinkers

| Test | Cause | What changed | Confidence |
|---|---|---|---|
| aKnifeFromTheSlotFlies (alive false) | Setup. The ticked thrower died of the world border on the first tick, which cuts the technique short | Test: the thrower is invulnerable; message adds health, last damage, past the border. Why no dropped knife was listed is not explained | Medium |
| aSonicWardTakesAFifthOffTheBoomPerPiece (15.0 vs 8.0) | Not found. `SonicWard` reads right and 8.0 is the warded blow; the unwarded zombie lost 15 for a blow of 10 | Test: health read before and after, both must live; message prints both zombies' health, pieces, helmets and mob data | Low |
| ragingArmorHitsHarderWhenHurt (4.375 for 4.25) | Not found (third pass). `RagingPlate` reads right | Debug: the blow's worth entering the damage event, leaving it and landing, and the class behind Raging | Low |
| theViseRepairsModifiesSwapsAndNames (not named) | Likely design. Tinkers' own Writable takes a book and quill at the station, and the station's work is asked before Engraving | Debug: the message leads with the takers and Writable's level. Call for Ian in the report | Medium |

Calls for Ian (defaults in bold): a book and quill at the vise, when the page has a name on it: **Engraving first, a
blank book stays Tinkers' Writable**, or retire Writable, or leave the first book to Writable. `MobBudgets` on hand-tuned
wardens (Watchlamp 80 health to 17): **leave it, the budget is the rule**, or list wardens out.

Follow-ups worth an issue: `h.relativePos` in other mods' messages and assertions (Command's HubLiftGameTest);
Burnt against the other bosses' wooden or burnable arenas; a mock player leaked by one test changes others (despawn,
boss reveals), so a harness sweep that logs them out at each test's end would retire a class of failures.
