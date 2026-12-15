[← GameTest first run: triage by reading, 2026-12-14 (index)](../gametest-triage-2026-12-14.md)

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

