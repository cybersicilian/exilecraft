# Process command centres: every diegetic process against the Cooking for Blockheads bar

Ian, 2026-12-07: "Audit every diegetic process, make sure there's an intuitive flow, that it can be done manually,
and that there's a multiblock version that acts as a command center (moving items automatically, but not shortcutting
timing, and shows stages for multiple tasks), and is generally more intuitive - all to the standard of Cooking with
Blockheads."

Audited 2026-12-07 against the process registry (53 processes, docs/process-registry.md), the code under
`mods/exile-core` and `mods/exile-tinkers`, and docs/processes.md. The live matrix is the **Hub** column and the
**Command centres** table of [process-audit.md](process-audit.md), written by `python3 tools/diegetics/audit.py`
from the registry's `hub` field and [tools/diegetics/hubs.json](../tools/diegetics/hubs.json).

## The bar

What Cooking for Blockheads does well, and what each hub is held to:

| Check | Cooking for Blockheads | Our rule |
| --- | --- | --- |
| **Manual** | Every appliance (oven, sink, fridge) works on its own | Every stage works alone at its station, by hand, with no hub. The hub is never the only road (soft gates) |
| **Pick** | The cooking table lists what you can make from every connected store; missing items show | One pick at the hub's rack: lit cards can be made now, dim ones are one short, from the room's chests, crates and your pack |
| **Moves** | The table pulls from the fridge and counters; the oven takes and gives through its slots | The hub carries the item from store to station and between stations, loading it as a hand would. The carry is seen: a carried ghost along a dust trail at walking pace |
| **Timing** | The oven still takes its time per item | Each stage runs at its station on the station's own clock. **The hub never makes a stage faster than the same station worked by hand at the same grade.** Hand strokes still speed a stage. Hub upgrades add courier speed, job slots and parallel stations, never stage time |
| **Stages** | The oven's slots show each item cooking | The hub's plate shows every job as a row of stage chips (done, running with time left, waiting, stopped with its why-mark); the panel's Jobs tab is the same table, filterable by stopped. Icon and figure first, words on hover |

The shared core that does this is one framework ([#2669](https://github.com/cybersicilian/exilecraft/issues/2669)):
the workshop table's batch grows into a job with a route of stages from the registry's `feeds`; a courier moves the
item; a stage board draws it. Every hub below is a consumer of it, not its own system.

## Findings

1. **Manual: all 53 pass.** Every process has steps, a how-to card, a test kit and a GameTest, and each station works
   by hand alone. Nothing needs a hub to be done.
2. **One hub is close to the bar: the lab.** The Chemist's bench picks from storage, sends each batch to an idle
   appliance that runs it in full time, and puts products in an out crate. It falls short only on stages: its panel
   shows one batch and a count of busy appliances, not a row per batch.
3. **The kitchen, the model for all this, fails it.** The Cook's Table cooks the dish on the table on its own clock
   (`Kitchen.cookSeconds`, faster with each appliance kind); the cooking pot, stove and kettle are only checked as
   present, so a dish skips their steps and time. One dish at a time, so no stages for several.
4. **Four chains have no hub at all**: the cellar (kegs, barrels, crocks, hooks), the kiln yard (form, dry, fire),
   the smithy chain (bloomery, hearth, arm, quench, assembly) and breeding in the greenhouse. Each is carried by hand
   between steps, and the only way to find what is ready is to walk to each block.
5. **Two hubs half meet it**: the apothecary (repeats from the shelves, but water, heat, bellows and bottling are by
   hand, and no view of the cauldrons together) and the textile room (drying racks outside the room, hides carried by
   hand, no drying rate shown).
6. **Three meet it by being one-stage**: the joinery's recipe rack and the Arcana study craft at once from storage,
   which is the Cooking for Blockheads table itself; the factory is Act 9's own command centre over machines.
7. **Twenty-three processes stand alone on purpose**, each with its reason in the registry's `standalone`: knapping
   and carving (the hand on the piece is the work), one-verb or one-wait processes whose multiblock is another
   machine (salt pan: evaporation tower #2341; rod holder: fish weir #2354), and storage, town and infrastructure
   blocks that hubs draw on but that have no stages.
8. **Intuitive flow**: twelve hand steps still surprise (the stump's second use, the bow drill's hidden odds, the pit
   kiln's lining checked only at lighting, a cold cauldron that looks fine, a too-cold forge blow that cracks, and
   more). They are listed with a fix each in [#2677](https://github.com/cybersicilian/exilecraft/issues/2677).

## The core, as built (#2669)

Written and built 2026-12-07: Core compiles, the rules' unit tests pass, and the Core GameTests with ChemLib pass for the lab and workshop (`LabGameTest`, `WorkshopWorldGameTest`). Not yet seen in a client: the Jobs band and the courier's arc are a line on the play checklist (#2489).

| Piece | Code |
| --- | --- |
| A job: stages (carry, work, collect), one tick at a time; only a hand stroke takes time off a work stage; stop and resume in place; walking-pace carry time | `libs/exile-rules/.../ProcessJob` (`ProcessJobTest`) |
| The board: a row per job, a chip per stage, stopped first, at most 8; the tally for the plate | `libs/exile-rules/.../StageBoard` (`StageBoardTest`) |
| The courier: the carried item rides an arc across the room with a dust trail (server particles, no client code) and is set down with a sound | `exile_core/process/hub/Courier` |
| Board to panel: rows into the Jobs band, the jobs gauge, the first stopped row for the State band | `exile_core/process/hub/HubBoard` |
| The Jobs band: `MachineHost.jobs()` (none by default), `MachinePanel.Job` and `Chip` on the wire, drawn under the seven bands only when there are jobs; a one-click stopped-only filter on the client; a click on a row ghosts its station (`MachinePanels.JOB`) | `multiblock/panel/`, `ui/client/machine/MachinePanelScreen`, `MachineKit.stage` |
| The lab on it | `workshop/Batch` holds a `ProcessJob`; `ApplianceBlockEntity` takes a batch through the courier's carry before its work, refuses strokes while it is carried, stops it with why (`power`) while an electrolysis cell has no current; `WorkshopPanel.jobs()` lists every batch, table-held and waiting products included |
| GameTests | `LabGameTest.twoJobsShowAsRowsAndRunInFullTime`; `WorkshopWorldGameTest.aLeftBatchKeepsItsTimeAndStrokesOnlyTakeTimeOff` now checks a carried batch takes no stroke and the carry takes nothing off the work |

A hub joins by implementing `MachineHost.jobs()` with `HubBoard.jobs(entries, lookups)` over its own `ProcessJob`s, and
moving items with `Courier`. Batches saved before the core load at their work stage, as they were.

## Hub by hub

| Hub | Host | Act | Processes | Short of the bar | Issue |
| --- | --- | --- | --- | --- | --- |
| Lab | Chemist's bench | 0 | lab, flame test | Meets it (GameTests pass; client look on #2489) | [#2670](https://github.com/cybersicilian/exilecraft/issues/2670) (proof of the core) |
| Kitchen | Cook's Table | 1 | prep table, cooking pot, stove, tea kettle, cook's table | Built (#2671, #2856, #3132): each dish cooks at a free appliance of its kind in its whole time, prep then pot as two stages, FD pot recipes loaded into real heated FD pots on FD's own clock, the courier carrying out, on and back, a row per dish (not compiled; see below) | [#2671](https://github.com/cybersicilian/exilecraft/issues/2671) |
| Cellar | Larder | 1 | keg, fermentation barrel, pickling, larder | Hooks, crocks, kegs and barrels meet it in code (not compiled; see below; kegs and barrels #2731) | [#2672](https://github.com/cybersicilian/exilecraft/issues/2672) |
| Kiln yard | Built kiln, formed | 1 | clay forming, pit kiln, charcoal pit, kiln | Meets it in code (not compiled; see below) | [#2673](https://github.com/cybersicilian/exilecraft/issues/2673) |
| Smithy | Trip-hammer forge, formed | 7 | crucible, blast furnace, forge, assembly, salvage, vise | Meets it in code (not compiled; see below) | [#2674](https://github.com/cybersicilian/exilecraft/issues/2674) |
| Apothecary | Alchemy bench | 0 | cauldron, apothecary | Meets it in code (not compiled; see below) | [#2675](https://github.com/cybersicilian/exilecraft/issues/2675) |
| Textile | Loom table | 1 | tanning, textile | Meets it in code (not compiled; see below) | [#2676](https://github.com/cybersicilian/exilecraft/issues/2676) |
| Greenhouse | Greenhouse, formed | 3 | genomics | Meets it in code (not compiled; see below) | [#2678](https://github.com/cybersicilian/exilecraft/issues/2678) |
| Joinery | Carpenter's table, bench ladder | 0 | stump, recipe rack | Meets it (one-stage, from storage) | — |
| Arcana | Arcana bench | 1 | arcana | Meets it (one-stage, from storage) | — |
| Factory | Factory controller | 9 | factory | Stages partial (Works lists machines) | — |

Where a hub is a formed machine (kiln, trip-hammer forge, greenhouse), the hand road is the act before it: the pit
kiln and Act 0 crucible stay finite early (rule 5), and the hub is the multiblock version the same process grows into.

### The kitchen, as built (#2671, #2856, #3132)

Written 2026-12-07 (#2671), 2026-12-09 (#2856), and 2026-12-11 (#3132), **not compiled or played**. `food/kitchen/Dish` is one dish as a
`ProcessJob` along a route of stations. The Cook's Table picks a free appliance of the dish's last need (the pot after
the board); a dish that also needs `prep` gets a free prep appliance before it. Its stages: carry out, prep, carry on,
cook, carry back, serve. The Jobs band shows both work stages in one row, a click ghosts the station the dish is at or
going to. Farmer's Delight cooking-pot recipes (`compat/fd/FarmersPot`, behind `ModList` and `ByName`, #3132) appear in
the Recipe band when stocked, load ingredients and container into a real heated `farmersdelight:cooking_pot`, track
FD's own `CookTime` and heat state (`ProcessJob.syncLeft`/`completeWork`), and carry the finished meal back from FD's
output slot. GameTests: `CooksTableWorkGameTest.aPrepThenPotDishRunsBothStagesInItsWholeTime`,
`FarmersPotHubGameTest.kitchenHubRunsFarmersDelightPotRecipe`.

Calls made by default (Ian may overrule):

- **The time is shared, never added to.** The dish's whole time (`Kitchen.cookSeconds`, as the table kept it alone) is
  split: a third at the prep appliance, the rest where it cooks. Only the courier's walks add time.
- **With no prep appliance free, the dish cooks its whole time where it cooks**, as before, rather than waiting.
- **A prep appliance is free again once its stage is done**; where the dish cooks stays held until it is served.
- **Farmer's Delight's cooking pot: the hub loads it as a hand would** and runs FD's own pot recipes in the pot's own
  time ([#3132](https://github.com/cybersicilian/exilecraft/issues/3132)). Until then the courier holds the pot for a
  kitchen dish only and FD's recipes run by hand.

### The kiln yard, as built (#2673)

Written 2026-12-08, **not compiled or played**. `pottery/KilnYard`, ticked by `KilnForm` while the formed kiln runs.
The yard is every container within 6 blocks of the hatch (3 down, 2 up), never the kiln's own cells. One courier
carries one load at a time: unfired pieces in, then fuel and kindling, then an igniter, through the hatch's own
`offer` and `ignite`, so the firing time is the hand's (`KilnHatchBlockEntity.firingTicks`, shared with lighting).
Fired pieces go back to the first container with room. The Jobs band has a row per piece stack: carried in, firing
(time left), carried out, done (in a chest); stopped rows say why (`full_load`, `fuel`, `kindling`, `igniter`,
`chests_full`, `held`, `by_hand`). GameTest `KilnYardGameTest.aYardLoadFiresInTheHandsTimeAndEveryPieceShowsItsStage`.

Calls made by default (Ian may overrule):

- **Only `#exile_core:pottery/firable` is carried in.** Sand and clay balls kept near the kiln stay put; the kiln still
  fires them by hand.
- **The Yard setting: Full loads (default), Fire now, By hand.** A firing costs the same fuel for one piece as for a full
  chamber, so the default waits for a full kiln. Fire now fires what is in (one click, "told to fire") and returns to
  Full loads once lit. By hand stops the courier.
- **No drying or cooling stage.** Neither exists by hand (a formed piece fires at once; fired pieces come out at once),
  and the hub never adds time to a stage, so "formed" is a piece waiting in a container at its carry in, and the
  carry out stands in for cooling. A drying mechanic would be its own issue.
- **Coke stays the coke oven's** (one mod per job): its own yard carries it ([#2729](https://github.com/cybersicilian/exilecraft/issues/2729), below).
- The pit kiln stays Act 0's hand road; forming stays by hand.

### The coke yard, as built (#2729)

Written 2026-12-09, **not compiled or played**. `compat/ie/IeCokeYard`, ticked from the coke oven panel's hold check
(`IeFurnacePanel.held`, at the head of every IE master's tick) while the oven runs. Immersive Engineering's formed coke
oven is the hub; the yard is every container within 6 blocks of its master (3 up and down), never an IE machine's own
cells. One courier carries one load at a time, and only puts things in the oven's slots as a hand would: the coke out
first (so the oven never stops full), then a filled creosote can, then an empty can to the container slot once the
tank holds a bucket's worth (IE fills it itself), then coal to top up the input. IE runs each batch on its own clock,
upgrades and all. The Jobs band has a row per load: carried in, coking (the batch under way plus the rest of the stack),
carried out, done (in a chest); stopped rows say why (`chests_full`, `by_hand`, `oven_held`). The panel's Yard setting
is Courier carries (default) or By hand. GameTest `IeCokeYardGameTest.aYardCarriesCoalInAndCokeAndCreosoteOut`
(skipped without IE).

Calls made by default (Ian may overrule):

- **A small hub of its own on the oven's panel**, not the kiln yard reaching the oven: the oven keeps its own timing
  untouched, and the panel it already has (#2588) carries the Jobs band.
- **Anything IE cokes is carried in, except logs**: a chest of building logs near the oven isn't charred; charcoal
  from logs stays the hand's at the oven.
- **Creosote leaves in cans the yard holds** (buckets, jerrycans), one bucket's worth at a time; with no empty can in
  the yard the tank fills and IE stops the oven, as it would by hand.

### The smithy, as built (#2674)

Written 2026-12-08, **not compiled or played**. `exile_tinkers forge/trip/SmithyHub` (picks, jobs, board),
`SmithyRun` (one tick of a job), `SmithyRoom` (the room), `SmithyJob` (the saved job), ticked by `TripHammerForge`
while the forge is formed. The room is everything within 6 blocks of the shaft (3 up and down): the nearest bloomery
hearth (a blast furnace taphole, formed or not), quench bath and assembly bench, and every chest and barrel as a
store. The forge's panel lists, on its Recipe band, every part the room's metal makes, from plain ingots in the stores
or from ore when a bloomery stands there; a click starts a job. The courier carries the piece: ore into the bloomery
(its own clock; the job waits for the metal it taps), the metal to the hearth (heated tick by tick on the hand's rule,
`ForgeEvents.heat`), onto the anvil in front (`WorkpieceBlockEntity.layForHub`, the part's outline chalked as the part
wheel would), where the arm strikes the hand's best blow per cam turn and each blow is a stroke off the stage; a piece
that cools below working heat is lifted back to the hearth; the finished part comes back to the hub, not the smith's
pack, goes through the quench for a metal that takes one, and is set on the bench (`AssemblyBlockEntity.layFromHub`),
where it waits to be seated. Each job is a row on the Jobs band (carry, bloomery, carry, hearth, carry, anvil, carry,
quench, carry, collect); stopped rows say why (`missing`, `busy`, `bloomery_cold`, `lifted`, `forge_held`,
`arm_still`, `no_smith`). The plate's third gauge counts jobs. GameTest
`SmithyHubGameTest.twoJobsShowAsRowsAndOneHeadTakesTheHandsHeatsAndBlows`.

Calls made by default (Ian may overrule):

- **A pick is one part.** A whole tool is its parts picked one by one; seating at the bench stays the hand's (or the
  grand assembly table's, #2301).
- **The hearth takes a piece to halfway between working heat and the fire** (`SmithyRun.target`), the heat a smith
  takes it at by eye, so it is still workable after the walk to the anvil; the time is the heat rule's for that heat.
- **The quench is at once on arrival**: the temper is the one the piece's heat after the carry gives. Waiting for a
  chosen colour stays the hand's.
- **The arm still needs a smith within 5 blocks**, and the blows, grade and XP are that smith's; the smith who picked a
  job must be on line in the room to quench it. Without one the job stops with why, in place.
- **Ore goes through the bloomery only when no plain ingot of that metal is in the stores**; the crucible stays Act 0's
  hand road and is not part of the hub.
- **One piece on the anvil at a time**: a job that has begun its part keeps the anvil while it reheats; the others wait
  hot in the hearth.

### The cellar, as built (#2672)

Written 2026-12-08, **not compiled or played**. `food/larder/Cellar` (courier and board) and `CellarPanel` (the
larder's panel, plate on its right post), ticked by `LarderBlockEntity` while the larder runs. The cellar is every
larder and pickling crock within 6 blocks of the hub larder (2 down, 3 up); every other container there is a cupboard.
One courier carries one load at a time: cured cuts and finished pickles out to a cupboard first, then salted cuts to
free hooks, then each open crock kept going (a bottle of vinegar when the produce waiting is more than the brine
covers, the bottle back; then the produce; the lid when no more is coming). It works through the vessels' own calls,
so a cure and a pickle take their full days and the cool-room rule is unchanged. The Jobs band has a row per vessel at
work (filled, curing or pickling with days left, ready lit) and one for the carry under way; stopped rows say why
(`vinegar`, `warm`, `chests_full`, `by_hand`). A chip shows whole days for a stage of a day or more (`HubBoard.figure`,
"3d"). The carry and store helpers are shared with the kiln yard (`process/hub/Carry`, `HubStores`). GameTest
`CellarGameTest.aCureAndAPickleFromTheLarderTakeTheirDaysAndComeOutToAChest`.

Calls made by default (Ian may overrule):

- **A crock's kind is picked by hand.** The courier only keeps a crock going with the produce it holds or last held
  (remembered by the hub), so eggs and vegetables kept in the cellar's chests are never pickled unasked. That first
  piece is the pick; there is no rack card.
- **The Cellar setting: Cure and pickle (default), Cure only, Pickle only, By hand.**
- **Only salted cuts are hung; cheese wheels age by hand**, as how long a wheel ages is the player's call.
- **Kegs and fermentation barrels** ([#2731](https://github.com/cybersicilian/exilecraft/issues/2731), written
  2026-12-08, not compiled): one adapter per mod (`Ferment`, `BrewinKeg`, `VineryBarrel`), each live only with its mod
  loaded. A keg or barrel in reach is a row while it ferments (time left, read from the vessel's own clock by name or
  its screen data) and lit when ready; the courier carries what its bottom face gives to the cupboards, in every mode
  but By hand. Ferments are started by hand and take the mod's own time; a keg's fluid ferment is poured by hand.
  The keg's row shows its recipe's result through `KegFermentingMixin` (`LastFerment`). `FermentGameTest`.
- **A started keg is kept going** ([#2739](https://github.com/cybersicilian/exilecraft/issues/2739), Ian 2026-12-11,
  "items and the keg's fluid"; written 2026-12-13, not compiled): once a keg that has fermented stands idle (goods
  taken, any drink poured by hand), the courier lays its last recipe's item inputs back in through the top and fills
  its base by bucket from the cupboards, the emptied bucket going back (`Ferment.refill`/`load`, `BrewinKeg`, the
  `refill` carry in `Cellar`; the recipe is read as the keg's worker reads it, `KegBrews`, `KegWork.lack`). It only
  begins when the cupboards hold the whole batch, so no keg is left half laid, and it never starts a keg that has not
  fermented before. **Not built: the Vinery barrel's refill.** Its recipe's juice and bottle inputs have to be read
  off Vinery 1.5.6's jar first (the barrel keeps no last recipe; `VineryBarrel.refill` is the place).

### The textile room, as built (#2676)

Written 2026-12-08, **not compiled or played**. `workshop/TextileHub` (picks, courier, board), `TextilePanel` (the
loom table's panel and plate, a `CellHost` like the carpenter's table, and the ticker), `DryingRacks` (Twilight Forest's
rack read by its item handler and saved tag, and its look-at). Drying racks join the room by the tag
`exile_core:workshop/textile/rack`. The loom's Recipe band lists what the shelves can be hung into (leather, rawhide
strips, a rug: `#exile_core:textile/rack_goods`); a click queues one hide. The courier takes the hide off a shelf and
hangs it on a free rack through the rack's own handler, one item as a hand hangs it, so the rack dries it on its own
clock; for leather from a raw hide it first carries the hide and two bark strips to the loom and barks it there by the
hand's recipe (`exile_core:barked_hide`). Dry, the hide comes down to the shelf nearest the loom. The drying rate is one
rule, `DryingRacks.rate` (`CampRules.dryingRate`), called by the rack's weather mixin and by the board, so the time left
the board shows is the rack's. Each hide is a row on the Jobs band (barked, hung, drying with time left and rate
"1:40 ×1.5", carried to the loom, done); stopped rows say why (`missing`, `no_rack`, `wet`). The plate shows racks in
use, the best rate and the jobs. A rack's look-at shows its dial, and on a sneak-look the time left and the rate.
GameTest `TextileRoomGameTest.aHideTheLoomHangsDriesInTheRacksOwnTimeAndShowsItsRate`.

Calls made by default (Ian may overrule):

- **The racks the hub serves are every rack within 6 blocks of the loom (3 down, 2 up)**, not only the ones touching
  the room: racks dry best in the sun, outside. Racks touching the room also join it by tag.
- **The barking is done at the loom, at once.** It is a crafting-grid recipe with no time of its own; the carry to the
  loom is its stage. Barking at a stump stays the hand's road.
- **Dry goods go to the shelf nearest the loom**, unless the pick was a dyed one: then by a dye vat first (below).
- **Dyed picks (#2740, `workshop/TextileDye`, not compiled or played).** For each colour a vat of the room holds, the
  Recipe band adds a dyed card of each rack product and each dyeable good on the shelves (leather armour) that a dye
  dyes. The courier carries the good (after its drying, for a rack product) to a vat holding that dye; the vat dyes it
  through the game's own use of an item on a block, held by the courier's hand (a fake player), so the result is the
  vat's; the picker is paid by `TextileRoom.dyed`, the hand's hook, which never pays the courier's hand. Then the
  dyed good goes to the shelf by the loom. The row's "dye" chip is the dye of its colour; a row with no vat of its
  colour stops with `no_vat`. Leather is the rack product a dye dyes (#2747: leather and a plain dye make leather of
  that colour, `recipe/dyed_leather/`), so a red leather pick hangs the hide, dries it, dyes it at the red vat and
  shelves it. Which vat: docs/progression/DESIGN-CALLS.md § "Textile hub: which vat dyes a pick"; dyed leather:
  § "Dyed rack goods (#2747)". GameTests `TextileRoomGameTest.aDyedPickIsDyedAtTheVatAsByHandAndShelved` and
  `aDyedRackPickHangsDriesAndIsDyedAtTheVat`.
- **Racks still work by hand.** A hide hung by hand shows as a row (drying, ready to take) but the courier never takes
  it down.
- **Leather the hub takes down pays its picker Tailoring**, as the hand's take does, if the picker is on line.
- **At most 8 jobs queue**; a new pick clears the last picks' done rows.

### The apothecary, as built (#2675)

Written 2026-12-08, **not compiled or played**. `alchemy/ApothecaryHub` (courier and board) and `ApothecaryPanel`
(the bench's panel, plate on its first open side), ticked by `AlchemyBenchBlockEntity` while the bench runs. The room
is the one the bench already has (`Apothecary.room`): its cauldrons, and its storage as the shelves. One courier
carries one load at a time: a vessel to a finished brew first (a glass bottle, or a flask body for a flask), bottled
there through the cauldron's own `bottle`, and the filled vial carried back to a shelf, one vessel a trip; then water
to an empty cauldron (a water bucket off the shelves, the empty bucket put back; or a bucket's worth from a tank or
barrel touching the bench or a cauldron), poured in as a bucket fills it. A turning Create fan whose air reaches a
cauldron pumps its bellows through the cauldron's own heat, one pump every four ticks, the hand's fastest held use
(`ApothecaryHub.PUMP_TICKS`), so a fan is never faster than a hand. Heat is only read. The Jobs band has a row per
cauldron: water, heat, brew, bellows (the pumps left, in the hand's time), bottle, out; stopped rows say why (`cold`,
`pick`, `steer`, `bellows`, `first_vial`, `away`, `vessels`, `water`, `curdled`, `chests_full`, `by_hand`). A cold
cauldron stops at its heat chip, before the bellows. The cauldron saves who steered or repeated its brew
(`steersman`). GameTest `ApothecaryHubGameTest.twoCauldronsShowTheirStepsAndAColdOneStopsBeforeTheBellows`.

Calls made by default (Ian may overrule):

- **Steering stays the hand's.** A cauldron is brewed by steering it or by a remembered brew picked at the bench; the
  courier never picks a brew on its own, so a fresh cauldron stops with `pick`.
- **The courier bottles only a finished brew**: one repeated from a card or memory, one already being bottled, or one
  holding all the effects it can. A hand-steered brew with room for another effect waits for its first vial by hand
  (`first_vial`), so the courier never bottles a brew still being worked.
- **Bottling is for the brewer.** The vials, the brew's Alchemy XP and its Ledger lines are the steersman's, as by
  hand; while they are off line the cauldron waits (`away`).
- **Water only.** The courier fills with water, refilling a cauldron emptied by bottling and filling a new one; one
  tipped out by hand is left for its base until something is poured in. Other bases are poured by hand.
- **A fan pumps a first effect, or one a pump has begun.** It never starts a later effect on its own, so a weak field
  under the marker is not brewed in unasked.
- **Curdled cauldrons are left for the hand** to tip out; the courier refills them after.
- **Run/Hold only**, no courier modes: Hold stops the courier and the fans' pumping.
- Lighting fires stays the hand's; the board shows each cauldron's heat and the plate counts the hot ones.

### The greenhouse, as built (#2678)

Written 2026-12-08, **not compiled or played**. Exile Core's greenhouse takes a hub through `greenhouse/GreenhouseHub`
(installed by Exile Genomics; without it the house has no jobs), ticked by `GreenhouseBehaviour` while the house runs.
Genomics: `GreenhouseBreeding` (picks, courier), `GreenhouseCross` (the saved cross), `CrossBoard` (the board). The
stove's Recipe band offers a card for each pair of two lines of one crop among the seeds in the house's chests (any
container within 6 blocks of the stove, 2 down, 3 up), named for both lines ("Bountiful × Frost-hardy"); a click
queues a cross. The courier takes a seed of each parent from the chests and plants them, as a hand does
(`CropGenetics.planted`), in two free beds side by side with no other crop of the kind beside either. The crops grow
on their own random ticks under the house's climate and their growth gene: the hub never ages a crop. When both are
ripe it harvests them through their loot tables (`Block.getDrops`, so `CropHarvest` makes each seed a child of the
two), carries the seed to the plate and reads it there through a Breeder's Loupe kept in the chests, replants one seed
of the best line in the first bed, and carries the rest to a chest. Each cross is a row on the Jobs band: plant,
plant, grow (the slower parent's stage; time left from the pace the crops have kept since planting, at first
vanilla's expected pace), seed, read, replant, store, done; stopped rows say why (`no_bed`, `missing`, `loupe`,
`lost`, `chests_full`). The plate adds the jobs gauge while there are crosses. GameTest
`GreenhouseBreedingGameTest.aCrossThroughTheGreenhouseTakesTheCropsOwnGrowth` (Genomics).

Calls made by default (Ian may overrule; docs/progression/DESIGN-CALLS.md § "Greenhouse hub"):

- **A pick is a pair of lines.** The Recipe band is one click per card, so each card is a pair already in the chests,
  at most 16. Lines kept in a seed packet in the chests are offered too, and the courier takes one seed of a line out
  of its packet when no loose seed of it is there (#2751, `HubStores.takeOrUnpack`).
- **The best line** is the most yield times growth, a tenth more for each hardiness, a true-bred line first on a tie
  (`GreenhouseBreeding.score`). Hybrid vigour counts, so a fresh hybrid usually wins.
- **One seed of the best is replanted, in the first bed.** It grows on as a crop by hand; the hub does not keep
  selfing it. The second bed is left free.
- **The reader is the plate with a loupe in the chests.** Reading by hand is instant through the loupe, so the read
  stage takes no time; with no loupe in the chests the cross waits (`loupe`).
- **A parent taken by hand** sends the cross back to its start: two fresh seeds from the chests, two new beds.
- **The harvest pays the picker's first true line**, as the hand's harvest does, when they are on line.
- Hydroponic trays are not beds for crosses (farmland only).

## Order of work

1. [#2669](https://github.com/cybersicilian/exilecraft/issues/2669) the core, proved on the lab
   ([#2670](https://github.com/cybersicilian/exilecraft/issues/2670)).
2. [#2671](https://github.com/cybersicilian/exilecraft/issues/2671) the kitchen, the one that names the bar.
3. The four with no hub, by act: cellar #2672, kiln yard #2673, then smithy #2674 and greenhouse #2678.
4. Apothecary #2675 and textile #2676.
5. [#2677](https://github.com/cybersicilian/exilecraft/issues/2677) intuitive-flow fixes, any time: they are tells,
   independent of the core.

## Keeping it true

A new process names its hub in its registry entry (`"hub": "<id>"`), or `"hub": "none"` with a `"standalone"`
reason. A hub's checks live in `tools/diegetics/hubs.json`; when a hub issue lands, set its checks to `yes` and run
`python3 tools/diegetics/audit.py`. The audit faults an unknown hub or a `none` without a reason, and counts every
process whose hub is short of the bar.
