[← GameTest first run: triage by reading, 2026-12-14 (index)](../gametest-triage-2026-12-14.md)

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

