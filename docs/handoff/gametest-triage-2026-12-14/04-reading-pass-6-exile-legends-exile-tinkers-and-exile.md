[← GameTest first run: triage by reading, 2026-12-14 (index)](../gametest-triage-2026-12-14.md)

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

