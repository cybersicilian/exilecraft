# Late food: grow under control (Acts 6-9)

Ian's card, 2026-12-05: **add a late food problem** ([#2359](https://github.com/cybersicilian/exilecraft/issues/2359)).
After Act 4, food asks nothing new; the survive ladder's late rows are cold, hearing, radiation and vacuum. This page
is the design pass the issue asks for. Status: **design**. Nothing here is built. Numbers marked *draft* are defaults
(README rule 10). The choices that are Ian's are at the end (§ Questions for Ian).

The idea in one line: **where the sky or the air fails, a crop grows only in a room that makes up for it.** Each act
adds one test to the room. No new crops, and almost no new blocks.

Sources read: [food-systems.md](food-systems.md) § Late acts, [seasons.md](seasons.md) § What players have,
[multiblocks.md](multiblocks.md) (the greenhouse ladder and its hydroponic trays), README § "Rules every family follows", the survive, settle and
power ladders (Acts 5-9), `RoomClimate`, `CleanRoom`, `RoomSummary`, Core's `RoomClimates`, `CleanRooms`, `FieldWater`
and `PollutionEvents`, and issues #872, #981, #1075 and #2348.

## In short

| Act | Where | The problem | Verb | The answer | Reuses |
| --- | --- | --- | --- | --- | --- |
| 6 | The Otherside | No sun: crops don't grow | **grow under lamps** | A grow room: a closed room lit by grow lights | The room scanner (`RoomClimates`), `FieldWater`'s crop hook |
| 7 | Polluted country | Smog: crops grow slowly and carry mercury and arsenic (#981) | **grow clean** | A clean greenhouse: sealed and filtered | The clean room's SEALED and FILTERED tests (`CleanRoom`), `PollutionEvents` |
| 8 | The End | No sun, no soil | (Act 6's verb, new place) | The End joins the sunless list; soil is carried | Data only (see Q3) |
| 9 | The Moon | Vacuum: nothing grows outside | **grow sealed**, then **grow without soil** | A sealed room is a greenhouse (#1075); the greenhouse's hydroponic trays need no soil (#2348) | `CleanRoom`'s SEALED test; the form step; `Irrigation` |

Each test is one the builder already knows from somewhere else: walls and a roof (Act 0), lamps, an airlock and
filters (the clean room, Act 7's precision parts). The late food problem teaches nothing a player must unlearn.

## One rule underneath: the grow room

One pure rule, `GrowRoom`, judges the room around a crop. It has three tests, checked in the order a builder meets
them. A place says which tests it needs; most places need none, and then nothing is scanned.

| Test | Passes when | Needed where |
| --- | --- | --- |
| **LIT** | The room is closed and has one lit grow light per 16 floor columns (*draft*; at least one) | Sunless places (Act 6, Act 8) |
| **SEALED** | The clean room's SEALED test: closed, 2 doors or fewer | Vacuum (Act 9); clean air (Act 7) |
| **FILTERED** | The clean room's FILTERED test: one air filter per 64 open blocks | Clean air (Act 7) |

- A crop that needs a test and fails it **doesn't grow** (`CropGrowEvent.Pre` says no, as frost does today).
- Act 7 is the one soft case: a polluted crop still grows, slowly, and comes out tainted. The tests only make it
  clean and full speed (§ Act 7).
- A room's tests stack. A clean greenhouse in the Otherside needs LIT, SEALED and FILTERED.
- The clean room's third test (SURFACES: no crops, clean walls) is **not** used. A greenhouse is meant to hold crops.
- The numbers for SEALED and FILTERED are the clean room's own (`exile/clean_room/clean_room.json`). One airlock rule,
  one filter rule, in the whole pack.
- **Only where needed.** The room is scanned only for a crop in a sunless or vacuum place, or in a chunk whose air is
  past the taint line. Clean overworld fields pay nothing. This is how `FieldWater.frostHolds` already works: it
  scans only where the open air is freezing.
- **The cue.** When a crop fails a test and a player is near, they see a ghost of what the room lacks over the crop,
  as the clean room does today (`CleanRooms.cueFailure`): a glowstone for LIT, an iron door for SEALED, an encased fan
  for FILTERED. The first time a player tills farmland in a sunless or vacuum place, a process card stands by it
  ("Crops here need a lit room").

## Act 6: grow under lamps

**The problem.** The Otherside (Deeper Darker, opened by the Warden) has no sky. Act 6 is a long stay there: the
Delver maps the echo caverns, the excavator runs veins (#1074, make 6). Today torches grow wheat there as well as the
sun does, so the dark asks nothing.

**The verb.** Grow under lamps.

**The rule.**

- In a **sunless place**, a crop on farmland grows only in a room that passes LIT.
- Sunless places are a data list: `deeperdarker:otherside`, and the End at Act 8 (Ian's answers). Underground, low sun
  and off seasons need LIT too (§ Ian's answers, 1).
- A **grow light** is a block in `#exile_core:grow_lights`, counted only when lit, as the scanner counts heat today.
  Default members: glowstone, shroomlight, the three froglights, sea lantern, a lit redstone lamp, and the pack's
  electric lamps as they come. Torches, lanterns and fires are **not** grow lights: a flame isn't the sun (Q2).
- A lamp counts inside the room or in its shell (a glowstone set in the ceiling).
- One lamp per 16 floor columns (*draft*): a 4x4 patch per lamp. A 9x9 room needs 6.
- **Exempt:** plants of the dark keep growing anywhere: `#exile_core:crops/sunless` (nether wart, mushrooms, and the
  Undergarden's and the Otherside's own plants, if any).
- Grow lights are found or mined, not made. The Act 6 player brings glowstone or froglights down, or wires redstone
  lamps. That is the work.

**Code.**

- `libs/exile-rules/.../GrowRoom.java` (new, pure, unit-tested): the three tests, a `Need` set from the place, a
  `Verdict` naming the first failed test. It reads `RoomSummary` and `CleanRoom.Spec`, so SEALED and FILTERED are
  the clean room's code, called, not copied.
- `RoomClimate.Effects` gains `lamps` (one int). `RoomClimates.Tally.block` counts `GROW_LIGHTS` the way it counts
  `HEAT` (lit only). `Effects.NONE` and the rules' tests change with it.
- `mods/exile-core/.../world/GrowRooms.java` (new): the adapter, on the `CleanRooms` pattern. Data from
  `data/<ns>/exile/grow_room/*.json` (`sunless`, `vacuum`, `floor_per_lamp`, `shows`). It caches a verdict per
  4x4x4 cell for `RoomClimates.REFRESH_TICKS`, so a field of 200 crops scans its room a few times a minute, not 200.
  It cues the ghost.
- `FieldWater.onPre`: ask `GrowRooms.holds(level, pos, state)` first, next to `frostHolds`.
- Tags: `#exile_core:grow_lights`, `#exile_core:crops/sunless`.
- GameTest: a 4x4 farm in an Otherside-flagged test level grows with one lit glowstone in the roof, and doesn't with
  the lamp off or with torches only.

## Act 7: grow clean

**The problem.** Act 7 is the Wither, the first infinite sources and Oritech's machines. Smoke spreads by chunk. Two
things already happen or are designed:

- Built: crops in polluted air skip growth ticks (`PollutionEvents.onCropGrow`, from `PollutionAccess.cropGrowth`).
- Designed (#981, Ian: "yes, with a tell"): food from chunks with mercury or arsenic carries a toxin load, with a
  visible tell, and eating it builds sickness that charcoal cures.

Fields near a factory get slower and poison the cook. Moving the farm away works only until the smog spreads.

**The verb.** Grow clean.

**The rule.**

- A crop in a room that passes **SEALED and FILTERED** is in a **clean greenhouse**. There, pollution does nothing to
  it: no skipped growth ticks and no toxin stamp.
- Outside one, a crop harvested in a chunk whose air is past the **taint line** (pressure 0.25, *draft*) is stamped
  with the chunk's toxin load: each metal by the pressure and its own share of the chunk's air (#977, #2469), so
  coal and ore smoke taint food and wood smoke does not. #981 owns what the load does to the body, the tell and the cure.
- A clean greenhouse still needs light: sun through a glass roof in the overworld, or Act 6's lamps in a sunless place.
- The encased fan in the wall is the filter, as in the clean room. Its job is the same air; the player builds it once
  and knows it twice.

**Built (#2385, 2026-12-06; not yet compiled or booted).**

- `Toxins` (rules, `ToxinsTest`): the load is whole units of mercury and arsenic. Past the taint line a harvest
  carries `ceil(full × pressure)` of each: 6 mercury and 4 arsenic at full pressure (*drafts*), so just past the line
  it is 2 and 2. At or under the line, or in a clean greenhouse, none. `Toxins.growth` gives a clean greenhouse full
  growth. Since #977 and #2469 each metal also scales by its share of the chunk's air over `metal_share_at_full`
  (5%, *draft*): a chunk polluted only by a mercury source stamps mercury and no arsenic. Air from before #977 has no
  compound record and keeps the spec's split.
- `GrowRoom.CLEAN_AIR` = SEALED + FILTERED, judged by the clean room's own tests and numbers.
- `GrowRooms.cleanAir(level, pos)`: the cached verdict (per 4x4x4 cell, as LIT). A closed room that fails shows the
  players near the ghost of what it lacks (an iron door for SEALED, an encased fan for FILTERED, from
  `grow_room.json`'s `shows`); an open field shows nothing.
- `PollutionEvents.onCropGrow`: the room is asked only when smog would skip the tick; in a clean greenhouse it doesn't.
- `food/GrownWhere.java`: the global loot modifier `exile_core:grown_where` (file
  `data/exile_core/loot_modifiers/grown_where.json`, with `taint_line`, `mercury`, `arsenic`). It touches only blocks
  in `#exile_core:crops/taintable` (`#minecraft:crops`, `#c:crops`, melon, sweet berries, cocoa) and only food drops,
  so seeds stay clean. Clean country never scans a room. The load rides on the stack as the `exile_core:toxins`
  component (`ExileFood.TOXINS`).
- Stacking: two tainted stacks merge keeping the worse of each metal (`Toxins.Load.worse`, `FoodStacks.merge`); a
  tainted stack never merges into a clean one.
- GameTest `GrownWhereGameTest`: ripe potatoes in an open field drop tainted under heavy smog and clean in clean air.
  The sealed, filtered room is covered in `ToxinsTest`; an in-world greenhouse GameTest needs Create's encased fan in
  the test run.
- The body's side (#981, `body/MetalLoad`): eating a stack hands its `ExileFood.TOXINS` load to the body
  (`BodyData.metals`, `Toxins.Load.plus`). At `Toxins.Body.sickensAt` (20 units of the two together, *draft*: five
  meals just past the taint line, two at full smog) metal poisoning sets in (`Sickness.METAL_POISONING`: stamina,
  slowness, nausea) and comes back while the body still holds that much; the body sheds one unit of each metal a day
  (`clearSeconds` 1200, *draft*). The cure is activated charcoal, the charcoal draught (Act 0): while it lasts, metals
  eaten pass through, the body's load clears and metal poisoning lifts (`Sickness.Cure.CHARCOAL_DRAUGHT`).
- The tell (`food/client/TaintClient`): a tainted stack's icon takes a sickly olive wash, stronger the more it
  carries, with a speck in its corner; its tooltip says "Tainted", and with Shift held (the assay) the units of each
  metal. Dishes, kegs and stations already carry their ingredients' load (#2456, #2811).

## Act 8: the End (a new place, no new rule)

**The problem.** Act 8 opens the End. Like the Otherside it has no sky light, and its ground is end stone, which
doesn't till. Act 8's other homes are airships (settle 8).

**Default (Q3).** The End joins the sunless list. A farm there is Act 6's grow room on carried soil. That is a data
line, not a new rule.

**Why no new verb here.** The Hydroponic Bay's card (#2348, Ian) puts soilless growing at Act 9 and says "no soilless
growing before Act 9". Act 8 already has the most late food rows (58, against 1 at Act 7 and 1 at Act 9), so it is not
a valley. Q3 offers a small Act 8 hazard instead if Ian wants one.

**Code.** `grow_room.json`: `sunless` gains `minecraft:the_end`.

## Act 9: grow sealed, then grow without soil

**The problem.** On the Moon nothing grows in the open: there is no air. Its ground is regolith, which doesn't till,
and every block of dirt is a rocket's load (vehicles are limited by slots and weight).

**Verbs.** Two roads, both already on Ian's cards:

1. **Grow sealed** (#1075, settle 9): a room passing SEALED is a greenhouse in vacuum. It reads its own climate
   instead of the vacuum, as #1075 says. It needs light (sun through glass by the Moon's long day, or Act 6's lamps
   through its long night) and soil (carried up, or made by the Reclaimer, #2349).
2. **Grow without soil** (#2348): hydroponic trays, the formed greenhouse's Act 9 upgrade part (trays, lights and a
   nutrient loop), not a separate multiblock (#2490 M8: one greenhouse ladder). No farmland, no dirt to haul.

**The rule.**

- In a **vacuum place**, a crop grows only in a room that passes SEALED. Vacuum places are a data list (*draft*: the
  Moon's dimension and orbit, Rocketnautics' ids).
- **The bay passes LIT, SEALED and FILTERED by construction.** Its harvest is never tainted and it grows in vacuum.
  It takes no room scan.
- **What the bay asks for (the food side of #2348):**
  - each tray holds one seed of any crop that grows on farmland (`#c:seeds`, *draft*);
  - a tray grows at a watered field's pace: the same pace roll (`PaceTable.holdsBack`), no multiplier over a field
    (rule 2: its verb is "no soil, in vacuum", not "more food");
  - each stage draws water from the loop as a field would (`Irrigation.stageDraw`, mB);
  - each harvest takes one fertiliser from the Reclaimer (*draft*);
  - its lights draw power, 40 W per tray (*draft*). Unpowered, the lights go out and the trays stop. Nothing dies.
- Unformed, the bay does nothing new (its card). Upgrades come through its controller (design-calls-upgrades.md).

**Code.**

- `GrowRooms`: the `vacuum` list adds the SEALED need. This is #1075's growing half, so it lands with #1075.
- The bay is the multiblocks session's (#2348, blocked on the form step #2298). Its tray tick calls the same
  `PaceTable` roll and `Irrigation.stageDraw` as `FieldWater`, so one pace and one water rule hold for fields and
  trays. No change to `FieldWater` for it.
- GameTest: #1075's own (a two-door sealed room on the Moon grows a crop; with a third door it doesn't).

## Gotchas

- **Room size.** The scanner stops at 4,096 open blocks (`RoomScan.DEFAULT_MAX_VOLUME`), about 32x32x4. A larger
  greenhouse reads as open and fails every test. Split big farms into rooms, or raise the cap with care.
- **Doors and machines.** A Create harvester or the field gantry working through the wall must not count as a door.
  The clean room has the same question; whatever it answers holds here.
- **Frost.** `frostHolds` already reads the room. A grow room in the Otherside is cool earth (10 °C), so crops grow.
  A Moon greenhouse reads its own climate, so it needs a heater by night, as #1075 expects.

## Ladder and ledger (when built)

- Survive 6 and 7 gain a note naming the grow room and the clean greenhouse. Settle 9 already names the sealed
  greenhouse (#1075). Ladder nodes are the ladder session's; this page edits none.
- Ledger rows: none new for Act 6 and Act 7 (the lamps and fans already have rows). The bay's rows are #2348's.

## Ian's answers (2026-12-05)

1. **Where "no sun" applies:** wider than any option offered: "sunless dimensions, underground, etc., areas with
   less sunlight / off seasons". So the LIT test answers every place or time the sky fails a crop:
   - **sunless dimensions:** the Otherside now, the End at Act 8;
   - **underground and low sun:** a crop whose sky light is under 10 (*draft*) grows only in a room that passes LIT,
     in every dimension and from Act 0. Cellar and cave farms need grow lights;
   - **off seasons:** a crop out of its season grows as in season inside a room that passes LIT. The grow room is the
     greenhouse; this joins Serene Seasons' greenhouse rule and #872 rather than adding a second one.
   Gotcha: the first grow lights (glowstone, shroomlight) come from the Nether (Act 4). Before that, underground and
   off-season growing waits for lamps, and winter's answer stays stores (the larder, cellars) and frost-hardy crops.
2. **Grow lights:** bright lamps that burn nothing (glowstone, shroomlight, froglights, sea lanterns, lit redstone
   and electric lamps), one per 16 floor columns. Torches and fires don't count.
3. **Act 8:** no new rule. The End joins the sunless list; the greenhouse's hydroponic trays stay at Act 9.
4. **Carbon dioxide feeds a lit room (#3120, agent default).** A crop that grows in a closed, lamp-lit room where the
   air holds carbon dioxide may grow a second step at once (green motes over the crop), and that step takes some
   carbon dioxide out of the chunk's air. One lit kiln's smoke feeds a house fully (`grow_room.json`
   `carbon_dioxide`). Soot in the same smoke still slows the crops unless the house is a clean greenhouse.

## To file after the cards

One issue per act's piece, as #2359 asks: the grow room and `GrowRoom` rule (Act 6); the clean greenhouse and the
harvest stamp (Act 7, with #981); the End's sunless line (Act 8); underground, low-sun and off-season growing in a lit room (Ian's answer 1); the vacuum need in `GrowRooms` (folds
into #1075). The bay stays #2348. The summary in [food-systems.md](food-systems.md) § Late acts should point here.
