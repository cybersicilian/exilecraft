[← GameTest first run: triage by reading, 2026-12-14 (index)](../gametest-triage-2026-12-14.md)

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
