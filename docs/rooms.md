# Rooms: the long list

Ian, 2026-12-10: "We need a long list of rooms to flesh out room options." Towns are freeform; the rules name each
room from what stands in it ([houses.md](houses.md)). This is the list: 32 rooms the rules already weighed in code and
44 more written as data in `mods/exile-commons/src/main/resources/data/exile_commons/exile/room_types.json`, read by
`room/RoomCatalog` and scored by `RoomTypeRules` beside the rest.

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
- **Opens.** Each room names who in town gains which verb. These are design data (`unlocks`); the town code does not
  read them yet beyond the parent counts ([#3198](https://github.com/cybersicilian/exilecraft/issues/3198)).
- **Act** is when its fixture first comes to hand, not a gate: the room is judged the same in any act.

Fixtures with no block entity of their own (arrow racks, note blocks, Exile Core's kilns,
mills, moulds and baskets, Legends' notice board, toll post and disco ball) were added to `#exile_core:work_blocks`, so
the room scan sees them.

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
| Armoury | 3 | Guardhouse | a munitions rack or ammo crate | bed | **Arm The Watch** (Watch, Gunsmith): the watch carries guns |
| Barracks | 1 | Guardhouse | three beds; a weapon rack, armour stand or munitions rack | basin, flask shelf, iron bars | **Muster** (Watch): more guards stand the watch |
| Schoolhouse | 2 |  | three desks | bed, bar | **Teach Letters** (Scribe): new hands arrive able to take a skilled trade |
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
| Tackle Room | 0 | Farmhouse | a rod holder | bed | **Tie Tackle** (Angler, Fisher): hooks and nets mended, bait sold |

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
| Bathhouse | 1 | Bathroom | two baths | bed, stove, bar | **Take The Baths** (Town): townsfolk bathe here and come away rested |
| Prayer Hall | 0 | Shrine | eight prayer rugs or carpets; room for a congregation (60 blocks) | bed, altar, stove, bar, three seats, table, tableware, wardrobe, three shelves, three candles, two desks, any craft station | **Call To Prayer** (Cleric): prayers kept at their hours, without an altar |
| Prison Block | 1 | Cell | six iron bars in the walls; three beds; more room than one cell (41 blocks) | stove, bar, wardrobe | **Hold Prisoners** (Watch): the Watch holds more prisoners than one cell can |

Baths are their own furniture category (`bath`) now, not seats; a Bathroom counts them too. The Shrine Altar (`exile_core:shrine_altar`, act 0: cobblestone and a flower) is the plain altar any faith can raise, so an early Chapel or Shrine can be built (#3211).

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
