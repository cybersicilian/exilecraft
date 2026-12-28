# Rooms: the long list

Ian, 2026-12-10: "We need a long list of rooms to flesh out room options." Towns are freeform; the rules name each
room from what stands in it ([houses.md](houses.md)). This is the list: 32 rooms the rules already weighed in code and
60 more written as data in `mods/exile-commons/src/main/resources/data/exile_commons/exile/room_types.json`, read by
`room/RoomCatalog` and scored by `RoomTypeRules` beside the rest.

## Drying rooms

Hang plain rotten flesh for monster jerky (5 minutes). Rub it with salt on the stump first to cure it into
leather (10 minutes). A barked hide still gives leather in 8 minutes. Take the leather and hang it again for
Dry Leather (4 minutes). Those are base times. Wind, sun, smoke and warmth speed the rack.

The last stage needs **below 30% humidity**, outside or in a room. Direct rain and waterlogging stop it too.
Progress resumes when the air dries. Sneak and look at a pan or working rack to check the air and the rate.

Keep ordinary leather for bellows, gloves and dyeing. Dry it when you need a piece to hold its shape.

| Use | What Dry Leather does |
|---|---|
| Travelers’ armor and shield | Use it in the leather slots to gain Reinforced. The piece has a chance to avoid durability loss. Ordinary leather still works for the basic lining. |
| Tool parts | Cut bindings, bowstrings, maille and laces from it. Laces keep Rugged and gain Reinforced. |
| Backpacks | Sew two panels at the loom with two string, two iron ingots and a Tuned Core. Each upgrade base takes one more panel. |
| Riding and accessories | Use three for a saddle, two each for the Tackle Belt, Casting Glove and Powder Harness, or one for the Flank Bracer. |
| Everyday goods | Either grade works for belts and shoes. Cut one Dry Leather on the stump for two lengths of cordage. |

| To adjust a closed room | What to do |
|---|---|
| Drier | Use the salt you scrape from a salt pan on a dry pan. Add up to six portions. Use an empty hand to get them back. |
| More humid | Fill a pan with a water bucket. Water covers the salt until it evaporates. Keep the pan away from standing water if you want it to stay dry. |
| Warmer | Put a pan over a lit campfire. Extinguish the fire to stop heating. |
| Cooler | Put a pan over a snow or ice block. Remove the cold block to stop cooling. |

In a room of up to 64 open blocks each portion of salt subtracts 10 humidity points. A full water pan adds 30.
A pan spreads one extra heat or cold source from its support, even when empty. Larger rooms need more pans.
For example, in a 4 × 4 × 3 loft at 45% humidity, two portions of salt bring the air to 25%.

## How a data room is judged

- **Needs.** Every line of *Needs* must hold; a line holds when any one thing in it stands in the room. Each line is a
  line of the room card's checklist (`exile_commons.room_need.<need>`).
- **Ruled out by.** Any one of these and the room is not this kind, whatever else it holds: a bed keeps a workroom a
  workroom, a bar makes a hall a tavern, a headstone makes a mortuary a grave.
- **Wins over its parent.** A room that meets its needs adds a bonus on top of its pieces' weights, so three beds
  read as a Bunkroom, not a Bedroom, and a smoker alone as a Smokehouse, not a Kitchen. The judge may name a data room
  only when the rules scored it (`NEEDS_FIXTURE`).
- **Counts as.** A room counts as its parent for a town (`TownRooms`), so a parent's trades work there today: a Sawmill
  is a Workshop to the Woodcutter, a Menagerie a Museum to the Zoologist, a Barracks a Guardhouse to the watch.
- **Opens.** Each room names who in town gains which verb, and what the verb does in the town's books (`unlocks`:
  `does`, with `trade`, `good`, `amount`, `from` by kind). The town reads them from the data (`town/RoomVerbs`,
  [#3198](https://github.com/cybersicilian/exilecraft/issues/3198)); see [What the verbs do](#what-the-verbs-do).
- **Act** is when its fixture first comes to hand, not a gate: the room is judged the same in any act.

Fixtures with no block entity of their own (arrow racks, note blocks, Exile Core's kilns,
mills, moulds and baskets, Legends' notice board, toll post and disco ball) were added to `#exile_core:work_blocks`, so
the room scan sees them.

## Ventilation

Open a door or gate between rooms to share heat and moisture. Open an exterior door, a hinged
Macaw’s window or a floor or ceiling hatch to exchange air with the outdoors. An open hatch can
also connect two floors. Redstone works too. Closed and locked windows, fixed glass, decorative
shutters and waterlogged hatches do not pass air. Leave clear space on both sides of an opening.

The feather on the room panel shows the share of the climate reading that comes from outside
the room. Expand it to see humidity and where the air comes from. The panel updates on its next
check. Closing an opening restores the reading for the remaining connections. Air mixes without
merging rooms, beds or ownership. A missing wall or roof can still leave a room exposed.

- Open opposite exterior faces for a cross-draft. Two openings on the same side also help.
- Vent a steamy sauna into a cold hall to warm it. Watch for damp and rot in the hall.
- Dry outdoor air can help a curing rack. Rain can push it back above 30% humidity.
- Shut the door of an ice room to keep warm air out. Venting to colder air can help it freeze.

The model estimates the steady temperature and humidity for the current openings. Each open
block face contributes 12 units of exchange against the room’s volume (minimum 16). A full door
has two faces. Opposed exterior openings increase outdoor exchange by half. Connected rooms
use the same local outdoor weather and sunlight input. The server follows up to eight rooms,
32 covered probes and 8,192 additional cells per scan. Unloaded or over-budget paths contribute
no airflow. The one-minute clocks for material changes still apply.

## Freezing and thawing

Read the temperature on the room panel. To freeze a pool, chill a closed room with ice or a pan
over ice. Leave air above still water and keep bright lights away. To thaw it, light campfires or
add magma blocks. Ice and snow cool the room themselves, so a large store takes more heat.

| Room temperature | Exposed material | Result | Consecutive room checks |
| --- | --- | --- | --- |
| 0 °C or below | Still water with room air above | Ice | 3 |
| 0 °C or below | Water cauldron | Powder snow cauldron, same fill | 3 |
| 26 °C or above | Loose snow | One fewer layer | 1 |
| 26 °C or above | Powder snow or powder snow cauldron | Water, preserving cauldron fill | 2 |
| 26 °C or above | Ice, frosted ice or snow block | Water source | 3, or 2 at 40 °C |
| 40 °C or above | Packed ice | Ordinary ice, which can then melt | 6 |

A loaded room gets one check per minute. Heat also changes how moisture affects materials. A missed
check or unloading the chunk interrupts a freeze or thaw. The room can change up to eight blocks
per temperature check. Plan a basin for meltwater. Loose snow leaves no water, and open meltwater
evaporates in ultrawarm dimensions. Blue ice stays solid. Flowing water, waterlogged blocks and
covered pools do not freeze. A block light level of 12 or higher prevents freezing. A swimmer or
other entity in the water keeps its space clear. Vanilla weather and light can still act independently.

## Curing timber

Hang an untreated log, wood block, plank, stair or slab on a drying rack **inside a closed room
below 30% humidity**. A roof alone is not enough. A dry pan with salt helps. Check the rack
while sneaking. Opening the room, waterlogging the rack or losing the dry band pauses the cure.

| Hang one | Base time | Take one |
| --- | --- | --- |
| Log or wood | 10 minutes | Cured log |
| Planks | 5 minutes | Cured planks |
| Wooden stairs | 5 minutes | Cured stairs |
| Wooden slab | 2½ minutes | Cured slab |

The rack's usual heat and airflow modifiers still apply. Saw a cured log for cured planks.
Shape the planks into stairs, slabs, fences, gates, doors or trapdoors. Curing produces a common
dark wood across species. The material stays resistant after mining and rebuilding. Soap strips
surface finishes only. An already rotten board needs a seal or replacement.

## Heat and humidity together

The room panel uses one reading for both effects. Each loaded minute counts at the rate that applied
then. Cooling a room leaves earlier damage in place. Heating it speeds up only the next checks.

| Closed room | Effect |
| --- | --- |
| Hot (26 °C or more), damp (above 65%) | Timber rots in 10–20 minutes. Rotten wood crumbles in another 5–10. Thatch aging, bale composting, iron rust and copper oxidation also advance at double speed. |
| Hot and parched (below 15%) | Mud, muddy roots, wet sponges and mossy masonry dry twice as fast. |
| Freezing (0 °C or below) | Moisture-driven block changes pause. Water can still freeze and parched fuel still carries a fire risk. |
| Damp, above 0 °C and below 40 °C | Mushrooms can spread. Outside this range the room stops growing new caps. |

Heat leaves dirt-to-mud, gravel-to-clay and moss growth at their usual rates. Cured or sealed wood
still resists rot. For a drying rack without added fire risk, stay below 26 °C and keep humidity
at least 15% and below 30%. In a sauna, cure the bench before adding steam.

## Parched rooms

The room panel warns with flint and steel below 15% humidity or in hot, dry air below 30%.
Scrape salt out of a pan, add water or reduce heat.

Only surfaces exposed to the closed room change. A shared wall gets one sample per minute.
Surface drying pauses outside the parched band. Waterlogged blocks and containers are safe.

| Exposed material | Result | Parched minutes |
| --- | --- | --- |
| Mud | Dirt | 3–5 |
| Muddy mangrove roots | Mangrove roots | 3–5 |
| Wet sponge | Sponge | 10–20 |
| Mossy masonry with a known plain form | One step less moss, same shape | 12–24 |

Existing fire burns through exposed wood, bales, wool, leaves and other
[dry fuels](../mods/exile-core/src/main/resources/data/exile_core/tags/block/room/dry_fuels.json)
more readily. The latest band determines the bonus after consecutive at-risk samples.

| Air | Samples | Bonus to positive burn and spread ratings |
| --- | --- | --- |
| Hot, 15% to below 30% humidity | 3 | Half the base rating rounded down, up to 15 points |
| Parched, below 26 °C | 3 | The base rating, up to 30 points |
| Hot and parched | 2 | Twice the base rating, up to 60 points |

Curing or sealing timber does not prevent fire. Fireproof materials keep their immunity.
Dry air never starts a fire. The extra risk expires 75 seconds after the last at-risk sample
or when the chunk unloads. Replacing a block resets its exposure.

## Saunas

Build a closed room. Face a wooden stair into it as a bench, then put a salt pan directly over
a campfire. Light the fire. A magma block also works. The room panel shows **Sauna** and the
current treatment. Keep the room hot (26 °C or more). A second stove can help in cold climates.

| Treatment | How to get it | What happens |
| --- | --- | --- |
| Heat | Hot stove, no steam | Stay for 30 seconds to wash off grime. |
| Steam | Water in a heated pan and room humidity above 65% | Stay for 15 seconds to wash off grime and soiling. |

Both treatments thaw a chilled player. Stay in the same room and mode for the full time.
Water evaporates. Refill the pan for another steam bath, or let it dry to expose the salt again.
Steam also ages untreated wood, so cure the benches or seal them before filling the pan.
A town sauna counts as a bathroom and gives the town one community point.

## Damp cellars

Put water or filled cauldrons in a closed cellar and check the room panel for **Damp** (above 65%).
Remove water to bring humidity down. Heating can help, but speeds rot while the room stays damp.
The table gives base times above freezing and below 26 °C. Floors, walls, ceilings and freestanding blocks
all count. The next layer behind them stays dry.

| Exposed material | Result | Damp minutes |
| --- | --- | --- |
| Dirt, coarse dirt or rooted dirt | Mud | 3–5 |
| Gravel | Clay | 5–8 |
| Untreated logs, wood, planks, stairs, slabs, fences, wooden gates or trapdoors | Matching shape in rotten wood | 20–40 |
| Rotten timber | Crumbles away | 10–20 more |
| Hay or straw bale | Organic compost | 8–16 |
| Masonry with a mossy form | Matching mossy masonry | 12–24 |
| Bare copper | Next oxidation stage | 15–30 per stage |
| Rustable iron | Next rust stage | 20–40 per stage |
| Thatch | Weathered, then aged thatch | 15–30 per stage |

Wax copper or iron before placing it in the steam. Dormant or missing mod variants are skipped.
The room leaves block entities, waterlogged pieces and two-block doors alone. Normal outdoor
weathering still applies.

Use honeycomb on one block or use a bucket of pressed plant oil on a face to coat up to nine
timbers in a 3×3 square. You get the bucket back. A clear coat protects wood even after repainting.
It arrests existing rot without restoring the original wood. Soap removes the finish. Rebuilt blocks
need a new coat. Treated wood and crimson and warped boards already resist damp.

For a mushroom bed, lay a strip of podzol and plant a red or brown mushroom. Leave a neighbouring
square empty. Each damp minute above 0 °C and below 40 °C can grow one more cap. Keep a parent when harvesting.
Normal planting and light rules still apply. Dirt and rotten beds can change under the crop.

The clock runs on the server for rooms discovered by a room or house scan while the area is ticking.
Visits and house scans rediscover rooms after unloading. No offline time accrues. The times above
are earliest scheduled changes, with a cap of eight block changes per room per minute.

## The rooms already weighed in code

Bedroom, Kitchen, Tavern, Workshop, Farmhouse, Storehouse, Shop, Study, Shrine, Clinic, Guardhouse, Town Hall, Grave,
Tomb, Command Post, Market Hall, Museum, Cell, Smithy, Joinery, Apothecary, Laboratory, Weaving Room, Greenhouse, Clean
Room, Apiary, Cold Store, Dining Room, Library, Bathroom, Stable, Mine. Their rules stay in `RoomTypeRules` and
`RoomTypeNeeds`.

### The Town Hall room

The Town Ledger anchors the Town Hall: a room with the ledger in it is one, whatever else it holds, and the town owns it
(a shared room, docs/houses.md § Whose room). Its meeting table is a bell, or any table with two seats at it (Ian,
2026-12-11). A generated settlement lays out a one-room Town Hall in its style's materials beside its hall, on the first
lot by the street, with the ledger on its floor facing the door, a table and two benches, two banners and a lantern
(`<style>/town_hall`, written by `tools/command/town_hall_rooms.py`; `TownPlan.townHall`). The style's big hall keeps
its own rooms for its trades and grows stage by stage as before. Only when no Town Hall room fits does the hall carry
the ledger, set down on the floor under its first sign point (`SettlementPiece.ledger`); before 2026-12-11 it stood on
the sign point itself, a block or more up, and floated.

## The new rooms

### Homes

| Room | Act | Counts as | Needs (all of) | Ruled out by | Opens for townsfolk |
| --- | --- | --- | --- | --- | --- |
| Bunkroom | 0 | Bedroom | three beds | weapon rack, armour stand, basin, flask shelf, iron bars | **Take In Hands** (Hands): three ordinary hands lodge in one room, so a town grows past its bedrooms |
| Parlour | 0 |  | two seats; a rug, picture or plant | bed, bar, stove, desk, altar, tableware, any craft or shop station | **Pay Calls** (Town): neighbours visit each other on rest days; a liked neighbour lifts mood across houses |
| Dressing Room | 1 |  | two wardrobes | bed | **Fit Festival Dress** (Tailor): the Tailor dresses townsfolk for feast days |
| Pantry | 0 | Storehouse | two kitchen cabinets | stove, bed, prep table, cook's table, keeps cold | **Pack Meals** (Cook): the Cook packs meals for hands working far from town |

### Crafts and stations

| Room | Act | Counts as | Needs (all of) | Ruled out by | Opens for townsfolk |
| --- | --- | --- | --- | --- | --- |
| Kiln House | 0 | Workshop | a pit kiln or kiln hatch | stove, bed, crucible, blast furnace | **Char Timber** (Collier): the Collier chars timber at the kiln's hatch; **Fire Wares** (Glassblower): crocks, storage jars and bricks are fired for the town |
| Smeltery | 1 | Workshop | a crucible, blast furnace, smeltery or mould | stove, bed | **Cast Ingots** (Smith): ore becomes ingots in town; **Pour Plate** (Armorer): the Armorer pours plate at the blast furnace |
| Sawmill | 1 | Workshop | a sawmill, sawhorse or mechanical saw | bed | **Mill Boards** (Woodcutter): the Woodcutter sells boards and beams, not only logs |
| Masonry | 1 | Workshop | a mason table or stone saw | bed | **Dress Stone** (Mason): the Mason cuts bricks, tiles and pillars to order |
| Stamp Mill | 2 | Workshop | a stamp mill, rocker box or crushing wheels | bed | **Crush Ore** (Miner): ore is crushed and washed, so tailings give up their gold |
| Gristmill | 2 | Farmhouse | a millstone | bed | **Grind Flour** (Farmer): grain becomes flour, and the Cook bakes bread |
| Fletchery | 0 | Workshop | an arrow rack | bed, armour stand, munitions rack, ammo crate | **Fletch To Order** (Fletcher, Hunter): arrows and bows made to a player's order |
| Glassworks | 1 | Workshop | a glassblower | bed | **Blow Glass** (Glassblower): panes, bottles and lenses |
| Brewhouse | 1 |  | a keg or fermentation barrel | bar, bed | **Lay Down Casks** (Brewer): the Brewer ages drink, so the tavern never runs dry |
| Smokehouse | 0 | Kitchen | a smoker or smoking station | stove, bed, prep table, cook's table | **Cure Meat** (Butcher): the Butcher hangs meat that keeps a season |
| Saltery | 0 | Kitchen | a salt pan, pickling crock or brine | stove, bed | **Brine and Pickle** (Salter): the Salter puts up pickles and brined fish |
| Darkroom | 1 |  | a lightroom | light over 7, windows | **Print Photographs** (Builder): film is developed for players; the Builder works from prints |
| Map Room | 1 | Study | a globe or a drawing bench | bed | **Chart Roads** (Cartographer): the Cartographer charts the land around town and draws deeds |
| Drafting Room | 3 | Workshop | a schematic table or schematicannon | bed | **Draw Plans** (Builder): the Builder takes commissions from a schematic |
| Observatory | 7 | Study | an Arcana bench; a ritual brazier; eight panes of glass | bed | **Read The Sky** (Arcanist): the Arcanist works the night and moon-phase workings for coin |
| Ritual Chamber | 3 | Study | a ritual brazier, imbuement chamber or enchanting apparatus | bed, an Arcana bench | **Hold Rites** (Arcanist): the Arcanist keeps rituals going for the town |
| Engine House | 3 | Workshop | a steam engine or generator | bed | **Stoke The Engine** (Mechanic): the Mechanic keeps the town's mills turning |
| Factory Floor | 6 | Workshop | a factory controller | bed | **Run A Line** (Mechanic, Mechanist): a factory line makes one commodity for the market |
| Computer Room | 6 |  | a computer | bed | **Program Turtles** (Mechanist): the Mechanist sets turtles to the town's chores |

### Civic

| Room | Act | Counts as | Needs (all of) | Ruled out by | Opens for townsfolk |
| --- | --- | --- | --- | --- | --- |
| Sauna | 0 | Bathroom | a seat, a salt pan over a heat source | | **Take A Sauna** (Town) gives one community point |
| Armoury | 3 | Guardhouse | a munitions rack or ammo crate | bed | **Arm The Watch** (Watch, Gunsmith): the watch carries guns |
| Barracks | 1 | Guardhouse | three beds; a weapon rack, armour stand or munitions rack | basin, flask shelf, iron bars | **Muster** (Watch): more guards stand the watch |
| Schoolhouse | 2 |  | three desks | bed, bar, a scribe's table | **Teach Letters** (Scribe): new hands arrive able to take a skilled trade |
| Post House | 1 |  | a notice board | bed | **Post Errands** (Town): townsfolk post errands for players, and letters go between towns |
| Toll House | 2 |  | a toll post or toll bar | none | **Take Tolls** (Watch): the watch takes coin from travellers on the town's roads |
| Well House | 0 |  | a well or rain cistern | bed | **Draw Water** (Farmer, Gardener): fields stay watered through a dry spell |
| Feast Hall | 2 | Dining Room | three tables; eight seats; a hall of 120 blocks or more | bar, bed | **Hold Feasts** (Cook): the town holds feast days |
| Music Room | 1 |  | a jukebox or note block | bed | **Play Music** (Town): townsfolk play in the evenings |
| Dance Hall | 2 |  | a disco ball; a floor of 80 blocks or more | bed | **Hold Dances** (Town): dances on festival nights |
| Gallery | 0 |  | four paintings | bed, stove | **Hang Paintings** (Realtor): the Realtor buys and sells paintings |
| Menagerie | 2 | Museum | a cage | bed | **Keep Critters** (Zoologist): the Zoologist breeds critters for jars and cages |
| Terrarium | 0 | Menagerie | three jars, cages or tanks with a live creature; a potted plant; at most 80 blocks | bed, stove | **Study Critters** (Zoologist): live critters kept at home among plants (#1181); the Curating perks read it |

### Shops and services

| Room | Act | Counts as | Needs (all of) | Ruled out by | Opens for townsfolk |
| --- | --- | --- | --- | --- | --- |
| Strongroom | 2 | Storehouse | an iron door; two chests, barrels or crates | bed, windows | **Lock The Treasury** (Town): the treasury is out of thieves' reach |
| Tackle Room | 0 | Farmhouse | a rod holder or fishing lures | bed | **Tie Tackle** (Angler, Fisher): hooks and nets mended, bait sold |

### Faith

| Room | Act | Counts as | Needs (all of) | Ruled out by | Opens for townsfolk |
| --- | --- | --- | --- | --- | --- |
| Chapel | 1 | Shrine | an altar; four seats | bar, bed, dark altar | **Hold Services** (Cleric): weddings and burials |
| Ossuary | 5 | Shrine | a dark altar | bed | **Raise Sentries** (Hexer): the Hexer's bound dead keep the night watch |
| Mortuary | 1 |  | a coffin; a table | headstone, bed | **Lay Out The Dead** (Cleric): a wake for the dead, and their goods kept for heirs |

### Storage

| Room | Act | Counts as | Needs (all of) | Ruled out by | Opens for townsfolk |
| --- | --- | --- | --- | --- | --- |
| Granary | 0 | Storehouse | a basket or storage jar | stove, bed | **Keep Seed** (Farmer): seed is kept through winter for spring sowing |
| Tool Shed | 0 | Storehouse | two tool racks or toolboxes | workbench, anvil, bed, any craft station | **Lend Tools** (Hands): hands borrow a rack's tools to work a trade they lack tools for |
| Drive Room | 7 | Storehouse | an ME drive or controller | bed | **File Goods** (Hands): storehouse hands file goods into the ME network |

### Farm

| Room | Act | Counts as | Needs (all of) | Ruled out by | Opens for townsfolk |
| --- | --- | --- | --- | --- | --- |
| Hayloft | 0 | Stable | four hay bales or troughs | bed, animals in it, crops | **Winter The Herd** (Butcher, Shepherd): the town's animals are fed through winter |
| Potting Shed | 1 | Farmhouse | three potted plants; a composter | bed, crops | **Raise Seedlings** (Gardener, Herbalist): saplings and seedlings for the Gardener and Herbalist |

### Six more (2026-12-10)

These came out of fitting the town blueprints and the world's structures to their rooms (#3198). Each is a theme those buildings kept showing, with no room to read as.

| Room | Act | Counts as | Needs (all of) | Ruled out by | Opens for townsfolk |
| --- | --- | --- | --- | --- | --- |
| Bakery | 0 | Kitchen | a baking station or bread oven | bed, bar | **Bake For The Town** (Cook, Farmer): bread and pastry for the town's tables |
| Tannery | 0 | Weaving Room | a drying rack; a hide sack or a soaking cauldron | bed, stove, food storage, alchemy bench | **Tan Hides** (Tailor, Hunter): the hunters' hides are tanned to leather |
| Dye Works | 1 | Weaving Room | a dye vat | bed, stove | **Dye Cloth** (Tailor): cloth and wool are dyed to order |
| Bathhouse | 1 | Bathroom | two baths, or a hot pool (magma under the water); two washbasins or two baths | bed, stove, bar | **Take The Baths** (Town): townsfolk bathe here and come away rested |
| Prayer Hall | 0 | Shrine | eight prayer rugs or carpets; room for a congregation (60 blocks) | bed, altar, stove, bar, three seats, table, tableware, wardrobe, three shelves, three candles, two desks, any craft station | **Call To Prayer** (Cleric): prayers kept at their hours, without an altar |
| Prison Block | 1 | Cell | six iron bars in the walls; three beds; more room than one cell (41 blocks) | stove, bar, wardrobe | **Hold Prisoners** (Watch): the Watch holds more prisoners than one cell can |

Baths are their own furniture category (`bath`) now, not seats; a Bathroom counts them too. The Shrine Altar (`exile_core:shrine_altar`, act 0: cobblestone and a flower) is the plain altar any faith can raise, so an early Chapel or Shrine can be built (#3211).

### Three more (2026-12-11, #3217)

Themes the structure upgrade met with no room to read as. The default pick (DESIGN-CALLS § Room verbs) is the three
whose fixture the pack already has as a block of its own.

| Room | Act | Counts as | Needs (all of) | Ruled out by | Opens for townsfolk |
| --- | --- | --- | --- | --- | --- |
| Bell Tower | 0 |  | a bell | bed, stove, bar | **Ring The Hours** (Town): the hours rung over town lift Community |
| Scriptorium | 3 | Study | a scribe's table (Ars Nouveau) | bed, stove | **Copy Books** (Scribe): scribes copy the town's paper into books |
| Archive | 3 | Library | a lectern, six bookshelves | bed, stove | **Keep The Chronicle** (Town): in a town, the lectern opens the Chronicle as bound volumes (Exile Legends' Archive, #1428); lifts Community |
| Press House | 1 | Farmhouse | a fruit or olive press (Vinery's apple press) | bed, stove | **Press Fruit** (Gardener): the gardener's produce is pressed into drink |

Ian's pick from the rest (2026-12-11, #3217): the mess hall, the fisher's hut and the bathhouse as a hamam or onsen.

| Room | Act | Counts as | Needs (all of) | Ruled out by | Opens for townsfolk |
| --- | --- | --- | --- | --- | --- |
| Mess Hall | 0 | Dining Room | a stove or a cooking pot; two tables; six seats | bar, bed | **Cook For The Hands** (Cook): the cook feeds the hands where they sit |
| Fisher's Hut | 0 | Farmhouse | a crab trap (Crabber's Delight) or fishing net (Create Integrated Farming) | bed, stove | **Hang The Catch** (Fisher): the catch hung and dried keeps longer |

A mess hall must cook where it seats: tables and chairs alone stay a Dining Room, a home kitchen with one table stays a
Kitchen. The Bathhouse above reads a hamam or onsen as well as tubs: washbasins by a pool with magma laid under it (the
Seljuk hamam and the Japanese bath are fitted to it); a magma floor with no basins is no bath.

A holding cell needs no room of its own: a bedless room with an iron door and bars reads as a Cell since #3216, and a
fire with no pot over it is a hearth, not a stove, so a council fire is no kitchen.

## What the verbs do

Every verb in `room_types.json` is wired (2026-12-11, #3198) through one table, the rooms' own `unlocks`, and one
reader, `exile-commons` `town/RoomVerbs`; no room has code of its own. A verb is open while the town has the room (its
room count, so a Terrarium also opens what a Menagerie does) and, unless it is a place kind (`lodge`, `feast`,
`counts_as`), while its *who* lives in town: a trade, a specialist (by the path of its id, so `arcanist` is
`exile_frontier:arcanist`), `watch` (anyone standing the watch), `hands` (any grown townsperson) or `town`.

| Kind | Read by | What it does |
| --- | --- | --- |
| `lodge` | `TownRooms` (the room survey) | each bed in the room houses one hand; it is nobody's own room and stays open to newcomers until every bed is slept in |
| `community` | `Settlement.updateNeeds` | lifts everyone's Community need; each room kind once, at most 12 together |
| `festival`, `feast` | `Festivals` | a festival lifts Community more (at most its own lift again); a feast room lets the town hold one, as a tavern does |
| `keep` | `Settlement.spoil` | a good (or `*`, every good) spoils at a share of its rate; the best keeping wins, never under 0.1 |
| `yield` | `Settlement.produce` | a trade makes more a day; the best room for the trade wins |
| `make` | `RoomVerbs.work`, after the trades' day | each worker of the trade, two a room, turns the town's inputs into a good |
| `guards` | `Settlement.keepWatch` | more guards a room, never past half the town |
| `safety` | `Settlement.safetyWithGuards` | the town feels safer; each room kind once, at most 15 together |
| `coin` | `RoomVerbs.work` | copper a day into the treasury, a room |
| `teach` | `RoomVerbs.work` | workers below the level in their trade's skill are brought up to it |
| `errands` | `TownErrands.spare` | a fetch errand may send a player to a town that much farther |
| `tools` | `Settlement.updateNeeds` | workers' Work need counts them tooled when the town is short of tools |
| `mourn` | `Settlement.mourn` | a death on the town's ground takes that share of the usual safety |
| `counts_as` | the parent's own code | the room's parent does it (a Prison Block is a Cell and a Barracks a Guardhouse to the watch's `Cells`) |

Per-room kinds count at most three rooms of a kind. A town the economy's database runs makes and spoils there, so
`keep`, `yield`, `make` and `coin` act only in towns run here until the database reads the rooms too (#3305).

| Room | Verb (who) | Kind | In the books |
| --- | --- | --- | --- |
| Bunkroom | **Take In Hands** (hands) | `lodge` | each bed houses one hand (a shared room, open until every bed is slept in) |
| Parlour | **Pay Calls** (town) | `community` | Community need +3 |
| Dressing room | **Fit Festival Dress** (tailor) | `festival` | a festival lifts Community 4 more |
| Pantry | **Pack Meals** (cook) | `keep` | meals spoils at 0.5 of its rate |
| Kiln house | **Char Timber** (collier) | `yield` | collier makes 1.5x a day |
| Kiln house | **Fire Wares** (glassblower) | `make` | each glassblower (two a room) makes 0.1 furniture a day from 4 stone, 1 fuel a unit |
| Smeltery | **Cast Ingots** (smith) | `yield` | smith makes 1.5x a day |
| Smeltery | **Pour Plate** (armorer) | `yield` | armorer makes 1.5x a day |
| Sawmill | **Mill Boards** (woodcutter) | `yield` | woodcutter makes 1.5x a day |
| Masonry | **Dress Stone** (mason) | `yield` | mason makes 1.5x a day |
| Stamp mill | **Crush Ore** (miner) | `make` | each miner (two a room) makes 0.05 gems a day from 1 ore a unit |
| Gristmill | **Grind Flour** (farmer) | `yield` | cook makes 1.25x a day |
| Fletchery | **Fletch To Order** (fletcher) | `yield` | fletcher makes 1.5x a day |
| Fletchery | **Fletch To Order** (hunter) | `yield` | hunter makes 1.25x a day |
| Glassworks | **Blow Glass** (glassblower) | `yield` | glassblower makes 1.5x a day |
| Brewhouse | **Lay Down Casks** (brewer) | `keep` | drink spoils at 0.25 of its rate |
| Smokehouse | **Cure Meat** (butcher) | `make` | each butcher (two a room) makes 0.5 stores a day from 1 meat, 0.25 fuel a unit |
| Saltery | **Brine and Pickle** (salter) | `make` | each salter (two a room) makes 0.5 stores a day from 1 fish, 0.25 salt a unit |
| Darkroom | **Print Photographs** (builder) | `yield` | builder makes 1.25x a day |
| Map room | **Chart Roads** (cartographer) | `yield` | cartographer makes 1.5x a day |
| Drafting room | **Draw Plans** (builder) | `yield` | builder makes 1.5x a day |
| Observatory | **Read The Sky** (arcanist) | `coin` | 12 copper a day into the treasury, a room |
| Ritual chamber | **Hold Rites** (arcanist) | `safety` | safety +4 |
| Engine house | **Stoke The Engine** (mechanic) | `yield` | mechanic makes 1.5x a day |
| Factory floor | **Run A Line** (mechanic) | `yield` | mechanic makes 2x a day |
| Factory floor | **Run A Line** (mechanist) | `yield` | mechanic makes 2x a day |
| Computer room | **Program Turtles** (mechanist) | `yield` | miner makes 1.5x a day |
| Armoury | **Arm The Watch** (watch) | `safety` | safety +5 |
| Armoury | **Arm The Watch** (gunsmith) | `safety` | safety +5 |
| Barracks | **Muster** (watch) | `guards` | +1 guard on the watch a room (never past half the town) |
| Schoolhouse | **Teach Letters** (scribe) | `teach` | workers reach level 10 in their trade's skill |
| Post house | **Post Errands** (town) | `errands` | fetch errands reach towns 2x as far |
| Toll house | **Take Tolls** (watch) | `coin` | 6 copper a day into the treasury, a room |
| Well house | **Draw Water** (farmer) | `yield` | farmer makes 1.2x a day |
| Well house | **Draw Water** (gardener) | `yield` | gardener makes 1.2x a day |
| Feast hall | **Hold Feasts** (cook) | `feast` | the town can hold a festival (as with a tavern) |
| Music room | **Play Music** (town) | `community` | Community need +3 |
| Dance hall | **Hold Dances** (town) | `festival` | a festival lifts Community 5 more |
| Gallery | **Hang Paintings** (realtor) | `community` | Community need +2 |
| Menagerie | **Keep Critters** (zoologist) | `coin` | 6 copper a day into the treasury, a room |
| Terrarium | **Study Critters** (zoologist) | `counts_as` | worked through its parent (a Menagerie to the Zoologist and the Curating perks) |
| Strongroom | **Lock The Treasury** (town) | `safety` | safety +3 |
| Tackle room | **Tie Tackle** (angler) | `yield` | fisher makes 1.25x a day |
| Tackle room | **Tie Tackle** (fisher) | `yield` | fisher makes 1.5x a day |
| Chapel | **Hold Services** (cleric) | `community` | Community need +4 |
| Ossuary | **Raise Sentries** (hexer) | `safety` | safety +5 |
| Mortuary | **Lay Out The Dead** (cleric) | `mourn` | a death shakes safety 0.5 as much |
| Granary | **Keep Seed** (farmer) | `keep` | grain spoils at 0.25 of its rate |
| Tool shed | **Lend Tools** (hands) | `tools` | workers count as tooled when the town is short of tools |
| Drive room | **File Goods** (hands) | `keep` | every good spoils at 0.5 of its rate |
| Hayloft | **Winter The Herd** (butcher) | `yield` | butcher makes 1.25x a day |
| Hayloft | **Winter The Herd** (shepherd) | `yield` | shepherd makes 1.25x a day |
| Potting shed | **Raise Seedlings** (gardener) | `yield` | gardener makes 1.25x a day |
| Potting shed | **Raise Seedlings** (herbalist) | `yield` | gardener makes 1.25x a day |
| Bakery | **Bake For The Town** (cook) | `yield` | cook makes 1.25x a day |
| Bakery | **Bake For The Town** (farmer) | `keep` | grain spoils at 0.5 of its rate |
| Tannery | **Tan Hides** (tailor) | `make` | each tailor (two a room) makes 0.5 cloth a day from 1 hides a unit |
| Tannery | **Tan Hides** (hunter) | `yield` | hunter makes 1.25x a day |
| Dye works | **Dye Cloth** (tailor) | `yield` | tailor makes 1.25x a day |
| Bathhouse | **Take The Baths** (town) | `community` | Community need +3 |
| Prayer hall | **Call To Prayer** (cleric) | `community` | Community need +3 |
| Prison block | **Hold Prisoners** (watch) | `counts_as` | worked through its parent (a Cell to the watch) |
| Bell tower | **Ring The Hours** (town) | `community` | Community need +2 |
| Scriptorium | **Copy Books** (scribe) | `make` | each scribe (two a room) makes 0.25 books a day from 2 paper a unit |
| Archive | **Keep The Chronicle** (town) | `community` | Community need +1 |
| Press house | **Press Fruit** (gardener) | `make` | each gardener (two a room) makes 0.5 drink a day from 1 produce a unit |
| Mess hall | **Cook For The Hands** (cook) | `make` | each cook (two a room) makes 1 meals a day from 0.5 grain and 0.25 meat a unit |
| Fisher's hut | **Hang The Catch** (fisher) | `keep` | fish spoils at 0.5 of its rate |

## Misreads fixed (2026-12-11, #3216)

Ian: "let's improve room scanning". The structure upgrade's list of misreads, fixed in `RoomTypeRules` and its twin
`tools/structures/room_rules.py`, the room data and the furniture rows. Every town style still fits (`room_fit.py
check STYLE`, all 0 off); the world families need the pack's mod jars and are checked on the Mac.

- **A holding cell needs no bed.** An iron door and bars make a small room a Cell (a bedless one scores 4 in place of
  the bed); a Prison Block takes three beds *or* a cell's iron door (`cells_3`), with its bonus raised to 8 so a
  cauldron in a stronghold prison no longer reads it as an Apothecary.
- **A fire is a hearth, not a stove.** Campfires and Supplementaries' fire pit are the `hearth` category with no room
  hint. A hearth cooks only with a pot over it (each then counts 4 toward a Kitchen, and meets its stove need), so a
  shaman's lodge or a council fire is no kitchen. The Japanese kitchen got a clay cauldron over a fire pit in each
  variant.
- **Hay is fodder, not a trough.** Hay bales (vanilla, Macaw's Holidays) are `fodder` with no room hint: a Hayloft
  takes four of fodder or troughs, a farmhouse counts each at 0.25 and a stable at 0.5. Real feeding troughs keep
  `trough`.
- **Hints alone never make a Workshop.** It needs a bench, an anvil, a tool rack or one of its work blocks; the two
  lamp rows that hinted Workshop hint nothing now.
- **A Prayer Hall is at most 600 blocks** (a huge carpeted hostile hall is not one), **a Parlour is ruled out by an
  alchemy bench**, and **Barracks' bonus is 16**, so beds with one weapon rack read as Barracks, not Bedroom.
- **New furniture rows:** Ars Nouveau's scribe's table (desk), Beachparty's palm bar (bar) and mini fridge (food
  storage). Cultural Delights' oven already had its row.
- Left on #3216: the Smithy-vs-Workshop anvil case (a Smithy of 4 or more already outranks its parent since
  2026-12-11; recheck on the world families) and the census-only items.
