# Irrigation and water capture

Ian, 2026-11-29: "Irrigation systems for arid biomes for farming; and a water capture system (Gregtech is an
inspiration here)."

Status: step 1 (the dry rule) built 2026-11-29 in Exile Core `world/FieldWater`; steps 2 to 4 are a proposal. Issue #475.

## What the pack already has

| Piece | Where | What it does |
|---|---|---|
| Finite fluids | `datapacks/exile-world`, `pack/config/create-server.toml` ([worldgen.md](worldgen.md)) | No infinite water before Act 7; a hose pulley never treats a lake as infinite |
| Outdoor humidity | Exile Core `world/RoomClimates.outdoor` | The biome's downfall, +0.2 while it rains; read as `RoomClimate.Wetness` bands (dry below 0.3, damp above 0.65) |
| Crop rainfall ranges | Design tab, "Climate, soil and living things" (#21) | Planned: every crop has a dry / moderate / wet band and grows slowly outside it. Not built |
| Wells and rain collectors | #16, worldgen's "Wells, rain collectors and draining rivers are Exile Core's" | Planned, not designed. Old wells (wayside) already reach the water table at sea level |
| Terracing perk | Farming, Grower branch | "Cut hillside terraces that hold water and grow paddy crops anywhere" |
| Endless well | Oritech, Act 7 | The first infinite water |
| Pumps, pipes, tanks | Create (Act 1 to 3) | Move and hold water; nothing in the pack *makes* water |

So the gap: in a dry biome nothing stops a field (vanilla hydration is free forever), and nothing turns a place into
water except a lake you found. Both pieces below plug into the outdoor humidity reading that already exists.

## The one rule: in a dry place, watering a field costs water

Where the outdoor band is **dry** (deserts, savannas, badlands, the arid highlands and hot shrubland of the
Frontier ring):

- A crop on unwatered farmland grows at a third of its speed, unless it is a dry-band crop (millet, sorghum, cactus,
  prickly pear, saguaro; tag `#exile_core:crops/dry`), which grows at full speed.
- A crop on watered farmland grows at full speed, and each growth stage draws its water from whatever waters it.
  First draft: 25 mB per stage, 1.5 times that when the place is hot.
- A still water block within 4 (vanilla hydration) waters a field too, but in a dry place it holds one bucket and
  the field drinks it down; then it is gone. Pouring one bucket in a hole no longer waters a field forever.

In moderate and wet places nothing changes: rain does the watering and nothing is drawn. This is the dry slice of the
crop rainfall gate (#21), keyed on one tag, so the rule ships before the full per-crop climate table does. When the
table lands, "watered" simply reads one band wetter, and the Terracing perk makes a watered terrace read two (paddy
rice in a desert).

## Irrigation: three ways to water a dry field

| Piece | Act | Made from | How it waters | Its verb |
|---|---|---|---|---|
| **Ditch** | 0 | A shovel on dirt beside a water store (no recipe) | A dug channel, one block wide; farmland within 4 of it is watered. Every stage draws from the store at the ditch's head: a cistern, a well, a Create tank or pipe | Moves water to a field |
| **Olla** | 0 | Clay, fired in the pit kiln | A buried unglazed pot. Fill it with a bucket (1,000 mB); it waters the 3 by 3 around it at 40% of a ditch's draw | The thrifty one: a hand-filled garden that sips water |
| **Drip line** | 3 | Bronze pipe (bronze faces water) | Laid along a row, fed by Create pipes; waters the row and the rows beside it | Fertigation: whatever fertilizer is dissolved in its water feeds the soil's N-P-K as it waters |

A ditch is free and wasteful, an olla is cheap and slow to tend, a drip line is the factory version that also
feeds the soil. Each does a different job, so none is the last one plus a number.

## Water capture: what you get depends on where you build

The GregTech idea: a water source's output is set by the place (biome humidity, rain, the ground), shown before you
build, and it is a rate, not a pool you empty once. Exile-rules computes each rate as a pure function, so the
numbers are tested and tuned in one place.

| Piece | Act | Made from | Water from | Rate, first draft | Where it shines |
|---|---|---|---|---|---|
| **Cistern** | 0 | Stone and clay plaster | Rain on its open top, or on the roof of the room it stands in (the room scanner already measures that roof) | 4 mB per catchment block per minute of rain, times the biome's downfall | Wet and moderate land. In a desert it never rains, so it collects nothing; that is honest |
| **Dew cairn** | 0 | Loose stone, piled (a single block) | Dew at dawn | Up to 250 mB a day, from the night's temperature drop times the air's humidity, with a floor so a desert still gives some | Deserts and badlands: cold nights make up for dry air |
| **Well** | 0 dug, 1 windlass, 3 Create pump | A shaft to the water table; a windlass (wood and rope), then a mechanical pump | The aquifer under it | Recharge per day from the biome's downfall over the region (a river, oasis or swamp nearby raises it). Draw faster and the water table drops: the well runs dry until it recharges | Everywhere, but slow in a desert. Wells in one region share one aquifer, so friends overpumping one oasis all feel it |
| **Endless well** | 7 | Oritech | Nowhere: infinite | | Already in the pack |

A capture block shows its rate when you look at it (Jade): "dew 140 mB/day, 600 of 1,000 mB". Placing the item
shows the rate for that spot first, so a site survey costs no extra click.

A cistern and a Create fluid tank are both fluid handlers, so a pump, a pipe or a ditch head takes from either.

## How it fits

- **Finite world (#16):** this is the "wells and rain collectors" half of #16, plus aquifer recharge; draining rivers
  stays its own piece.
- **Climate (#21):** reads `RoomClimates.outdoor`; when Core's climate layer lands, seasons and pollution move the
  rates with no change here (pollution warms and dries a region, so a dirty town needs more water).
- **Room scan (#436):** the cistern's catchment is the scanned room's roof. A covered cistern also loses nothing to
  evaporation; an open one loses a little each hot day.
- **Soil (#21):** the drip line is how factory fertilizer reaches a field in Act 3 without hand-spreading.
- **Farming XP:** unchanged. Bringing a crop into its range by watering it counts as planting in range.
- **Material roles:** clay (formed and fired vessels) for the olla, bronze (faces water) for the drip line, stone
  for the cistern and cairn. No new material.

## Build order

1. **Built.** The dry rule: unwatered farmland in a dry place grows at a third, `#exile_core:crops/dry` at full;
   watered fields draw from still water. Pure rule `libs/exile-rules` `Irrigation` (`IrrigationTest`, 6); Core
   `world/FieldWater` on `CropGrowEvent.Pre` and `Post`, the ledger `FieldWaterData`, numbers in the finite-world
   table's `irrigation`; `FieldWaterGameTest` (3: parched desert, watered desert drinking its water, plains
   untouched). How it landed:
   - "Watered" is vanilla's farmland moisture (water within 4). Each stage's draw goes on a per-chunk ledger, and
     each whole bucket owed drinks the nearest still or waterlogged water block (within 4, then 8). So a water block
     is always whole: picking one up gives the bucket really there, and no half-drunk block can be refilled for free.
   - Moisture from flowing water whose source is out of reach still counts; the debt waits until a source is in
     reach.
   - `#exile_core:crops/dry` is empty: no dry-band crop is in the pack yet (millet and sorghum are #58's).
   - Seen in a dev client 2026-11-29 (Lens tour `irrigation`, comment on #475): the watered row ripens and drinks its
     water block while the dry row lags at about a third.
   - Readout (2026-12-09, Core `compat/jade/FieldJade`): looking at a crop in a dry place shows "Parched: grows at
     33%" with "Water within 4 blocks brings it to full pace", or "Watered: each stage drinks 25 mB" (38 when hot).
     Moderate and wet places and dry-band crops show nothing. Compiled: no; not yet seen in a client.
   - The greenhouse's cistern (#2381, Act 3) is a hand-filled cauldron that wets a greenhouse's beds; it is not
     step 2's rain cistern, which fills from the sky.
2. **Written, not compiled (2026-12-09).** Capture: exile-rules `WaterCapture` (rain, dew, recharge, draw,
   evaporation; `WaterCaptureTest`, 6) and Core `world/capture`: `rain_cistern`, `dew_cairn`, `well` (one block class,
   one block entity, `CaptureKind`), `AquiferData` (saved data, one aquifer per 8x8 chunks, lazy daily recharge),
   `Catch` (readings and rate lines), Jade `CaptureJade`, a fluid-handler capability on each (bucket, pipe; only the
   cistern takes water in). Placing one shows the spot's rate on the action bar; a bare hand shows water held and rate.
   Choices: an open cistern catches a 3x3 apron, a roofed one its room's floor area; a cairn's night drop is
   4 + 20 x (1 - humidity) C; a well pumps 20 mB/s into its 1,000 mB tank from the aquifer (16,000 mB, recharge
   3,000 x downfall a day, x1.5 with water within 8, floor 150). Rain/aquifer numbers are `WaterCapture` constants,
   not yet in the finite-world table. Still to do: GameTests per biome, art (vanilla stone models stand in), the
   windlass/pump tiers for wells, a Create-fluid-tank-style placement ghost, and seeing it in a client.
3. Ditch and olla, drawing from the stores in step 2.
4. Drip line with fertigation, once soil N-P-K exists (#21).

Art: every block drawn by vanilla's rules, not recoloured (the pack's block-art rule).

## Not in this proposal

Thirst, sprinklers, water quality and purification, and draining rivers. Each would be its own call.
