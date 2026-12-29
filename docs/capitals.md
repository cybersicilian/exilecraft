# The faction capitals

Four walled cities, one per world each, the seats of the factions that survived the Starfall:

| Capital | Structure | Ring (act) | Layout | Buildings | Rooms | Fittings | Towers | Lamps |
|---|---|---|---|---|---|---|---|---|
| Settler crown city ("Ashford, Seat of the Crown") | `exile_wilderness:capital_settler` | Settling, 1600 to 2800 (1), plains first | grid, square wall | 60 (15 kinds) | 121 (25 kinds) | 1,755 | 21 | 153 |
| Starwatch city ("Aelaris of the Great Glass") | `exile_wilderness:capital_starwatch` | Frontier, 3400 to 5000 (3), taiga first | rings and 8 spokes, round wall | 50 (13 kinds) | 112 (25 kinds) | 1,409 | 20 | 120 |
| Adherents' white city ("Grand Aester, Seat of the Light") | `exile_wilderness:capital_adherent` | Settling to Frontier, 2400 to 3600 (2), savanna plateaus first | terraces climbing to the seat (#2264), round wall | 48 (12 kinds) | not yet judged by Jev | not counted | 19 | 120 |
| Hollowed citadel ("Vrakgath, Citadel of the Hollow Star") | `exile_wilderness:capital_hollowed` | Hardlands, 5800 to 7400 (5), pillager country first | square rings, square wall | 50 (14 kinds) | 65 (23 kinds) | 1,081 | 23 | 121 |

Counts are for the planning seed 2027 on flat ground (`tools/capitals/plan.sh 2027`); a world's seed gives each city its own streets and lots. Names come from the culture's voice (`LandmarkNames`), so the quoted ones are examples.

- **Settler crown city.** The survivors' one place built to last: cobblestone and stone brick below, spruce frames above, dark oak for the crown's own rooms, red banners. The Crown Hall (a three-storey crenellated keep: throne hall, royal kitchen, council chamber, royal bedchamber, royal library, treasury) faces a paved plaza with two wells; round it the market hall, the Chapel of the Wake, taverns with inn rooms, smithies, bakehouses, the apothecary, weavers, carpenters, barracks with mess hall and armory, guardhouses, granaries, stables, houses and cottages. Villagers, iron golems, horses.
- **Starwatch city.** Round like the sky it reads: stone brick, calcite and polished andesite, birch inside, weathered and oxidized copper domes, tinted glass. The Great Glass (four storeys under a dome with an observing slit: star hall, chart archive, orrery room, lens room, the Provost's quarters, the observing deck) stands in a round plaza with sundials; the Library of the Watch (reading room, scriptorium), the Vigil Chapel under a dome, the refectory and its kitchen, the clock tower (clock keeper, clockworks with Create cogwheels, bell loft), observatories on the rings, lens works, dormitories of observer cells, the infirmary, herbaria, houses with studies.
- **Adherents' white city** ([places/grand-aester.md](places/grand-aester.md), #2266). Smooth quartz and calcite terraces, polished diorite courses, smooth sandstone for the gilt look and warm paving, light blue glass, white banners. The Basilica of the Lens (nave with confessionals, choir and treasury, the lantern with the lens under a dome) crowns the top terrace; the seminary (library, scriptorium), clergy houses with their refectory, the infirmary, pilgrims' hostels, an almshouse, the colonnade market, chandleries, wayside shrines, wardens' posts and houses with parlours climb below it. Real gold only on the altars. Villagers; the Basilica is a stand-in from the planner until the Blender model (`tools/structures/models/grand_aester/basilica.nbt`) can be placed as a template. Since #3415 (2026-12-13, not compiled) the Basilica is the designed model, placed whole: the building kind's `"template": "exile_wilderness:grand_aester/basilica"` makes the planner reserve the template's plot (84 x 106) and plan no shell or rooms, and `world/capital/CapitalTemplates` adds it to the city's start as a template piece, turned to the building's front. The city grew to radius 112 with one terrace (`rings: [0.67]`), which keeps all 48 buildings on eight CityDump seeds. Any capital's landmark building can use the field: give the kind the template's id, its x and z size as fixed `width` and `depth`, and its y size as `height`.
- **Hollowed citadel.** A war camp hardened into a city: deepslate, blackstone, dark oak, iron bars and chain, black banners, soul fire. The Hollow Spire (five storeys under a spire: sigil hall, war room, warlord's quarters, evokers' sanctum, relic vault, prison, watch-top with an alarm bell) stands in a blackstone plaza with braziers; the feast hall, the Shrine of the Hollow Star, war barracks, war forges, cell blocks, plunder stores, fletchers' sheds, captains' houses, open ravager pens, a crypt, watch posts, longhouses and war tents. Its people are hostile: pillagers, vindicators, evokers, ravagers. A raid target, not a town.

## How a capital is made

Two halves, so the city can be planned, tested and judged without Minecraft:

1. **The plan (pure Java, `mods/exile-wilderness/.../city/`).** `CityStyle` is the data (`data/exile_wilderness/exile/capitals/<culture>.json`): radius, wall, layout, ground blocks, shells (wall, upper, frame, floor, roof, window, door per building look), building kinds (zone, size, storeys, roof, rooms per storey, residents, loot) and room templates (purpose and items: a role from the decor palette, a spot, a count). `CityPlanner` lays the wall, towers and gates, the streets (grid, square rings, round rings and spokes, or terraces: concentric rings each a 4-8 block step above the one outside, retaining walls at the edges, stairs where the avenues and spokes climb, every building level with its own ring street, #2264), the seat in its plaza, then packs buildings along the streets by zone, each fronting a street (standing back along a path where the street runs aslant) with an alley between neighbours, and the street lamps. `BuildingPlanner` splits each storey into rooms with partition doorways and a ladder; `Furnisher` places each room's items (focal piece opposite the door, things along walls, in corners, rows of beds, chairs round tables, lamps hung from the ceiling) and adds light where a room is dark. A plan is a pure function of style and seed.
2. **The world (`mods/exile-wilderness/.../world/capital/`).** `CapitalStructure` finds dry, fairly level ground near its chunk (five candidate centres, the footprint sampled every 14 blocks: at most 6% water, ground spread at most 16 blocks between the 10th and 90th percentiles) and levels the city to the median. The city is cut into a `CapitalPiece` per chunk; every piece replans the same city (`Capitals` caches plans) and lays its own share: `CityGround` (levelling, paving, a skirt easing back into the land, lamps, plaza features), `CityWalls` (wall, merlons, banners, gates, towers), `CityMason` (foundations, storeys, walls, windows, partitions, doors, ladders, roofs: gable, crenellated, flat, spire, dome, tent, open pen) and `CityInterior` (furniture from the style's decor palette, loot, residents). Placement is the landmark placement (one copy in its ring, guaranteed within the border). Entering a capital records and announces it like a landmark.

Decor palettes (`data/exile_wilderness/exile/decor_palettes/capital_<culture>.json`) map each role to installed decor mods with a vanilla fallback; `python3 -I tools/decor/check_decor_palettes.py --blocks <blocks.json>` checks them.

## Every room judged by Jev

Each room of all three capitals was described to Jev (TypeSafe System One) by what is in it and where (never by its intended purpose), and asked in one request:

- **purpose** (choice): which of the city's room kinds is this, from its furnishings alone;
- **furnished** (score 0 to 4): bare, sparse, adequate, well furnished, lavish, for its purpose;
- **culture** (score 0 to 4): clashes, off, neutral, fitting, unmistakable for the culture's brief;
- **crowded** (noul): too full to walk through or use;
- **missing** (choice): the one addition that would most make it read as its purpose (or, when it reads as another room, set it apart from that room);
- **extra** (choice): the one thing that least belongs.

`tools/capitals/jev_rooms.py` then changed each room template by majority over its rooms: add what it lacks (`"by": "jev ..."` on the item), cut what does not belong, thin what crowds, take back an addition that made the room read as another and never add it again (`"jev_never"`). Rounds replan and rejudge every room until nothing changes; a holdout seed (4049) is judged once, unchanged, as the audit.

| Pass | Rule | Rooms judged | Read as meant | Furnished | Culture | Changes | Pass cost | Running cost |
|---|---|---|---|---|---|---|---|---|
| 1 | one addition a round, while under "well furnished" (p >= 0.4) | 5 x 298 + 306 | 96% to 96% | 2.34 to 2.43 | 2.63 to 2.69 | 85 | $0.1895 | $0.1897 |
| 2 | two additions a round (p >= 0.25), take back what confuses | 5 x 298 + 306 | 96% to 97% | 2.43 to 2.66 | 2.69 to 2.75 | 149 | $0.1916 | $0.3813 |
| 3 | settle: bans, and "set it apart from" when mistaken | 5 x 298 + 306 | 97% to 98% | 2.66 | 2.75 to 2.76 | 33 | $0.1921 | $0.5734 |
| audit | after 4 hand fixes, judged once | 298 + 306 | 98% (holdout 97%) | 2.66 (2.67) | 2.75 | 0 | $0.0647 | **$0.6381** |

In all, **5,995 Jev calls, 15,191,698 input tokens, $0.638** (Jev 1.14 at $0.042 per million input tokens; output is free), the running cost including the key spike and two probes. Every call is in [`capitals/jev-ledger.csv`](capitals/jev-ledger.csv) with its tokens, cost and running cost; each pass's report (per-round table, every change, every template's final scores) is in `capitals/jev-report-<pass>.md`. 190 items in the room templates were added by Jev, 6 by hand after its verdicts.

**Hand fixes after Jev** (where its options could not separate two rooms): the Hollowed relic vault shows its relics on an altar with candles and skulls (it read as the plunder store); the Spire's watch-top got an alarm bell (a `bell` role added to the Hollowed palette) instead of the cot Jev gave it; the Provost's quarters lost the orrery that made them a study and gained the Watch's banners; the scriptorium copies star tables at a chart table. Starwatch clockworks got Create cogwheels (a `gears` role) before pass 2, since nothing in its palette said clockwork.

**Still read as a neighbour** in the audit (single rooms, near ties): the relic vault (as the evokers' sanctum), the council chamber (as the throne hall), the royal library (as the council chamber), the Provost's quarters (as a bedroom), the scriptorium (as the reading room); observer cells read as a star desk half the time. Each is a fair reading of a room that shares furniture with its neighbour.

## Running it

- Plan without Minecraft: `tools/capitals/plan.sh [seed] [culture] [layout json] > plan.json` (JSON of every building and room, with an ASCII map per city; a layout given replaces the culture's, and a terraced one adds each cell's ground height).
- Judge with Jev: `TYPESAFE_API_KEY="$(gcloud secrets versions access latest --secret=typesafe-api-key)" python3 tools/capitals/jev_rooms.py --name <pass> [--rich] [--rounds N] [--prior-tokens T]`. `--rounds 0` judges once (an audit); it edits the style files in place, so review the diff. Raw logs go to `tools/capitals/out/` (ignored).
- Tests: `./gradlew :exile-wilderness:test --tests 'com.cybersicilian.exile_wilderness.city.*'` (`CityPlannerTest`: every style plans a city, buildings apart and inside the wall, every door on a street, every room furnished, lit and reachable, every role in its palette, the same seed the same city).
- In game: `/place structure exile_wilderness:capital_settler` (or `_starwatch`, `_hollowed`), `/locate structure exile_wilderness:capital_settler`.

## Decisions

- **Levelled, not terrain-following.** A capital is levelled to the median ground of its footprint and eases back into the land over an 8-block skirt; sites with much water or uneven ground are refused. Streets that follow hills would need stairs and retaining walls everywhere; a plateau inside a wall reads as built.
- **Planned once, laid per chunk.** One structure piece per chunk replanning from style and seed (cached), instead of a piece per building, keeps the start small to save and lets every block (lamps, banners, roofs over the street) be drawn by whichever chunk holds it.
- **Rooms are data.** Every room is a template of roles and spots, so Jev can change it and a datapack can too; decor comes from the per-culture palettes with vanilla fallbacks.
- **Rooms are typed by their plan (#1686).** Each Settler and Starwatch room template names the Commons room type it is built as (`"type"`: the throne hall and star hall a town hall, the market floor a market hall, the taproom a tavern, chapels shrines, the forge a smithy). Exile Core's `house/RoomPlans` carries the lookup (Wilderness' `CapitalBuildings.room`), and Commons' room typer adopts the planned type ahead of the rules (source "plan"), so the capital's town counts its rooms as built and `/exile scanroom` shows them. A room a player refits inside a capital keeps its planned type. The parlour and bell loft name none and are typed by what is in them.
- **On the realm's seat (#1685).** In a world with a history, each capital's structure set names its people (`"seat": "settler"`), and `LandmarkPlacement` stands the guaranteed copy at that people's seat in the ledger (`HistorySeats`: a SEAT, or the Starwatch's ORDER_HOUSE, whose spot lies inside the capital's ring; standing first, then the oldest, then the lowest id), steered toward the preferred biome like any copy. The city then takes the seat's name, spelled as the Chronicle spells it (`calc.SiteNames`), in one of its titles. Exile Legends hands the sites over before each start's spawn (`RealmSitesShown` -> `ExileServices.realmSites()`). A world without a history, or whose seat lies outside the ring, keeps the spread and the voice-made name. A seat on wet or broken ground can still be refused by the city's own site survey, as a ring copy can.
- **Hostile citadel.** The Hollowed capital spawns its illagers persistent: it is the late raid target of the Hardlands.
- **Loot by room kind, held to the ring's act (#1687).** Every chest (and every kitchen's barrels, and the plunder store's barrel) names its own table, `exile_wilderness:chests/capital/<culture>_<room kind>`: treasury, royal chamber, library, armory, forge, guard post, footlocker, clinic, weaver, carpenter, home and kitchen for the Settlers (act 1); the Provost, astronomer's desk, chart archive (a chest added for it), observer cell, infirmary, storeroom, home and kitchen for the Starwatch (act 3); the relic vault, warlord, captain, armory, forge, plunder store, raider, crypt and kitchen for the Hollowed (act 5). The tables are generated from `tools/progression/site_loot/capitals.json` by `site_loot.py` (as the Sunken Foundry's are), so they follow the structure loot rules: no vanilla gear, emeralds or XP, nothing cut or of a later act, coins by the act's worth (a treasury or vault triple, a kitchen none). Buildings no longer carry a loot table: every chest names its room's. Change a table in the site file, then run `python3 tools/progression/site_loot.py capitals`.

## Open work

- #1684 In-game look pass (not booted by an agent).
- #3121 Set pieces from the seat's history. Written 2026-12-13 (not compiled): `CapitalStructure` reads the seat's
  site and account into a `CityHistory` (pure, `city/`), every piece carries it, and `CityScars` lays it over the
  finished city: a ruined quarter (8 buildings when the seat was razed, 3 when its account tells of a sack or siege),
  a memorial stone on the plaza naming the account's dead, and a crypt under the plaza when the seat's house keeps a
  tomb on the same land. The plan itself is unchanged, so a world without a history lays the same city as before.
- #1686 The Settler and Starwatch capitals as living Commons towns. Since 2026-12-05 each is founded as one town at
  its middle (`#exile_commons:one_town`, docs/townsfolk-and-merchants.md), and its rooms are typed by their plan
  (above). A founded capital now heads its region’s roads even when a neighbouring town has more people.
  The in-world check remains under [#3806](https://github.com/cybersicilian/exilecraft/issues/3806).
