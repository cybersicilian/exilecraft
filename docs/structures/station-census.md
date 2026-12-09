# Vanilla work stations in structure templates: census, rooms and multiblock fit

Scan of 2026-12-05, read-only. Sources: vanilla 1.21.1 (`minecraft-client.jar`) plus all 417 jars in
`pack-run/client/mods`. 10,646 template files read; 1,139 place one of the 16 target blocks (1,058 unique paths, of
which 1,056 have a target after dropping 81 duplicate paths; a mod's copy wins over vanilla's). The 2026-12-02 scan in
`docs/structure-rewrites.md` counted the same jars without de-duplicating: 630 crafting tables and 548 furnaces there,
589 and 501 here.

Scripts in `tools/structures/station_census/`; data (`station_templates.pkl`, `census.json`, 2 MB) is rebuilt by them, not kept: `collect.py` (resumable reader, one jar at a time; keeps only templates that place
a target, in `station_templates.pkl`), `stations_census.py` (analysis, writes `census.json`), `report_tables.py` (the
tables below), `probe.py` (dumps the stations of named templates with their neighbours). The full-pack `templates.pkl`
the brief asked for was not written: census.py stalled at 0% CPU with the machine at load 400+, and the coordinator had
it killed. `station_templates.pkl` holds every template that matters here in the same `(jar, path, size, blocks)` shape.

## Definitions

- **Cells** are template-local. *Air* = the template places air; *void* = inside the bounds but nothing placed
  (structure void, so the world's terrain stays); *oob* = outside the bounds.
- **Not a work place** (decor use), checked in this order: a grindstone hung on a wall or ceiling; part of a run (two or
  more of the same block among its six neighbours, so it is building material); explicit air under it (stations over
  void or below the template floor stand on terrain and count as supported); standing on stairs, a wall, a fence, a
  chain, a hopper or bars (an ornament); no open face (all four sides and the top are blocks that are not air or decor).
- **Room class** reads blocks within 3 horizontally, 1 below to 2 above, scored by keyword: smithy, kitchen,
  library, apothecary, workshop, textile, cartographer. The station itself and other stations score 2, ordinary blocks
  1. Log walls score 0.25 each and at most 0.75 in all, and any one block name counts at most 2, so a log cabin or a
  wall of barrels cannot outvote a station. A score under 1.5 is *other*. **Outdoor/ruin** = nothing solid in the 4
  cells above the station, whatever the room scored (`content_class_counts` in census.json has the unroofed rooms
  classed anyway).
- **Carvable** (removable without changing the building): torches, lanterns (not sea lanterns or jack o'lanterns),
  candles, pots and potted plants, flowers, grass, ferns, saplings, small mushrooms, carpets and moss carpet, cobwebs,
  vines, lichen, buttons, pressure plates, levers, tripwire, redstone wire, signs, banners, heads, chains. **Not
  carvable:** slabs, stairs, fences, walls, trapdoors, doors, panes, bars, beds, chests, barrels and other containers,
  glass, leaves, ladders, and any other station.
- **Floor stamps** (pair, row3, corner, bench2x2), the best of the four rotations (row3 also tries the station in the
  middle). Outcomes: *air* = every extra cell is placed air with a block or terrain under it; *carve* = needs decor
  removed; *merge* = an extra cell holds another target station, so the two fold into one multiblock; *no-fit* =
  blocked (b), nothing under it (u) or out of bounds/void (o).
- **Box stamps.** *shaft*: the 3-cell column above the station must be open (air or carvable), and the 24 cells around
  it air or a full block, which would be bricked over. *shaft_roof*: the same, but the column may also pass through
  full blocks, punching a chimney through the ceiling. *kiln3*: a 3x3x3 cube behind the station with the station
  centred on one face (y-1..y+1). *kiln3_floor*: the same with the hatch at the bottom centre (y..y+2). Outcomes: *air*
  / *fit* (air or full blocks to brick over) / *carve* / *no-fit*. A box *fit* often means building the kiln into a
  wall or the floor, so read it as "possible with masonry work", not "free space".

## Key findings

1. **3,068 placements in 1,056 templates, but only 1,694 (55%) are work places.** The rest are decor, and
   decor wants a non-working look-alike or a pack decor block, not a multiblock:
   - Building material: 122 looms in trek's jungle villages form a foundation ring over stilts. 88 furnaces,
     72 crafting tables and 36 blast furnaces are in runs: crate stacks in trek's floating farm, furnace walls.
   - 163 grindstones hang from ceilings and walls as chandeliers and brackets (mvs cathedrals 94, tlc lost castle 28).
   - 574 have no open face.
   - 173 stand on stairs, walls or fences: birch_trade's eave anvils, 33 of the mes mega ship's crafters on wall
     posts, and 60 brewing stands set on posts like table tops.
2. **Where the work places are:** castle/fort/keep 400, village/town 364, standalone house 351, outpost/tower/camp
   173, dungeon 99, ruin 41. By mod: trek 387, vanilla 276, nova_structures 249, mvs 138, incendium 118,
   create_ltab 117, terralith 75. **Concentration:** 791 templates hold work places; the top 50 hold 418 (25%) and
   the top 100 hold 639 (38%), so most placements are spread across a long tail of templates with one or two
   stations each. A runtime stamp has to carry the bulk. Hand reworks pay off only for the top few dozen.
3. **Floor stamps fit well; boxes don't.** Of the 1,694 work places, 1,531 (90%) take at least a *pair*, 1,291 (76%)
   take a *row3* or a *bench2x2*, and only 163 cannot even take a pair. *Corner* is the worst floor shape, because
   stations stand against walls: a run along the wall fits, an L into the room is blocked. The *shaft* almost never
   fits as placed (furnace 16/303 with carving, 38/303 through a roof; blast furnace 4/81 and 9/81), and *kiln3*
   fits about 10% of the time, mostly by bricking into a wall.
4. **Rooms read clearly** (work places, roofed):
   - crafting tables are in workshops (215 of 357; 84 outdoors);
   - smokers in kitchens (102 of 175);
   - brewing stands in apothecaries (59 of 118; 48 outdoors);
   - looms in textile rooms (72 of 125);
   - cartography tables with cartographers (48 of 82);
   - blast furnaces (51 of 81), anvils, smithing tables and grindstones in smithies;
   - fletching tables (47 of 70) and stonecutters with workshops.

   Furnaces split: workshop 96, kitchen 54, smithy 33, other 54, outdoor 43.
5. **Merging matters for furnaces and smokers:** 123 furnace and 39 smoker corners and 116 and 40 benches fit only by
   absorbing a neighbouring station (rows of furnaces, stove + smoker counters). One kitchen or smithy multiblock
   should replace the whole run.

## Recommendations

**Three treatments, chosen per placement at runtime** (an extension of `StructureRewrites`' station step, which
already sees the piece):

1. **Decor uses (1,374): swap to a look-alike block, not a station.** Use the decor rules above. A loom foundation, a
   crate stack, a hung grindstone or a post-top brewing stand should become a pack decor block (a Chipped
   variant, a crate, a hanging lamp or an alchemy-shelf prop). It must not become a working multiblock.
2. **Work places that fit (1,291 row3 or bench, 240 more as a pair): stamp the class's station set** facing into the
   room, preferring row3 along the wall, then bench2x2, then pair. This matches the workshop-room framework
   (`workshop/`, hub plus touching parts), so the stamp is "hub + one or two parts", not a formed shape.
   `docs/multiblocks.md` keeps most of these stations as one block or a room. Formed shapes are only the kiln, the
   bloomery and the tier-4s.

   | Class | Station | Stamp | Fit (work places) |
   |---|---|---|---|
   | workshop | crafting table (stump/workbench + vice/saw) | bench2x2, else row3 | 186 bench, 268 row3, 329 pair of 357 |
   | workshop | fletching table, stonecutter | row3 | 48/70 and 45/68 row3, 67/70 and 63/68 pair |
   | kitchen | smoker, furnace, kitchen-class furnaces | row3 counter (stove + oven + prep); merge neighbours | smoker 126/175 row3-or-merge |
   | smithy | blast furnace + anvil + grindstone + smithing table | row3 hearth line; merge the cluster | blast furnace 68/81 row3 incl. merge |
   | apothecary | brewing stand (+ cauldron) | pair or row3 (bench + cauldron + shelf) | 113/118 pair, 95 row3 |
   | textile | loom | pair (one-block loom + spinning wheel) | 89/125 pair, only 67 row3 |
   | cartographer | cartography table | pair or row3 (desk + chart table) | 71/82 pair, 56 row3 |
   | library | enchanting table | bench2x2 or kiln3 (rooms are open) | 16/21 bench |
   | outdoor/ruin (about 420) | any | pair or row3; the space is open | |

3. **The kiln and the bloomery do not fit station positions; place them as new features or hand rework.** Only
   about 5% of furnace and blast-furnace work places take a bloomery shaft, even through the roof. About 10% take a
   3x3x3 kiln, mostly bricked into walls. Don't put formed shapes in the runtime stamp. Give smithies and kilns their
   own hand-built templates or jigsaw replacements, or place them outdoors next to the building, which needs a
   processor that can widen the piece; not covered here.

**Templates for a hand rework** (crowded, several distinct stations together, or high counts):

- *Smithy sets:* `neovitae:mini_dungeon/armoury` (6 distinct), `incendium:castle/rooms/2x1/blacksmith` (anvils +
  blast furnaces + grindstone), `incendium:castle/rooms/1x1/cryostasis_chamber` (8 smithing tables),
  `mvs:1_21_{0,4}/houses/tall_house`, `create_ltab:not__junos_house`, `trek:overworld/medium/desert_ranch`,
  `minecraft:illager_mansion/mansion_large_room22`.
- *Mixed "every station in one room" houses:* `trek:overworld/common/mushroom_house` (10 distinct in 11x11x11),
  `trek:overworld/medium/plains_cottage`, `terralith:unsorted/villager_outpost` (one of each), `trek:overworld/medium/
  explorer_cabin`, `additionalstructures:nether_villager_house_1`. Rework each into one or two themed workrooms.
- *Kitchens:* `tlc:lost_castle/castle_tm` (11 smokers) and `castle_ml`, `nova_structures:donjon/room/
  donjon_room_2x1x2_1` (8 smokers) and `donjon_room_2x1x1_4` (8 furnaces), `create_ltab:birch/birch_house_3`. Each
  should become one kitchen room, not 8 to 11 stamps.
- *Big multi-room pieces:* `incendium:sanctum/top` (19), `trek:overworld/rare/sunken_city` (15),
  `trek:overworld/rare/villager_island` (14), `trek:overworld/rare/pillager_mansion` (12), `goety:dark_manor/
  dark_manor` (11). Stamp most of these at runtime and hand-fix the few rooms with clusters.
- *Decor-heavy pieces* (swap only): the trek jungle villages (looms), the trek floating farm (crafting-table crates),
  mvs cathedrals and the tlc lost castle (hung grindstones), `trek:overworld/medium/birch_trade` (anvil brackets),
  `mes:*/mega_ship/*` (crafters on wall posts).

**Vanilla villages** (the obvious first target): 108 work places, 102 take a pair, 84 a row3 and 67 a bench2x2. The
runtime stamp covers them; no hand rework needed.

**Caveats.** The decor rules are heuristics checked by hand on trek's jungle villages, birch_trade, the floating farm
and the mes mega ship. "No open face" may catch a few real stations whose only open side is a slab or a stair.
Room-class keywords are coarse: furnace *other* (54) are mostly plain rooms with nothing telling around them. No
template was loaded in game. Jigsaw pieces are judged alone, so a stamp at a piece's edge may meet the neighbouring
piece's wall at generation time; a runtime stamp must re-check in the world.


# Tables

Templates read: 1139 (1058 unique paths, 81 duplicate paths dropped, mod copy kept over vanilla). Templates placing a target: 1056. Target placements: 3068.

## 1. Counts

| Block | Placements | Templates | Top namespaces |
|---|---:|---:|---|
| crafting_table | 589 | 377 | trek 204, nova_structures 121, minecraft 72, incendium 40, create_ltab 26, mvs 21 |
| furnace | 501 | 258 | nova_structures 113, trek 89, minecraft 83, mvs 73, create_ltab 29, tlc 28 |
| loom | 353 | 97 | trek 245, minecraft 29, mvs 28, nova_structures 19, terralith 6, goety 6 |
| smoker | 279 | 165 | nova_structures 65, trek 62, tlc 37, minecraft 22, mvs 20, create_ltab 17 |
| grindstone | 269 | 155 | mvs 100, trek 64, tlc 29, minecraft 23, nova_structures 20, irons_spellbooks 6 |
| brewing_stand | 227 | 168 | nova_structures 70, trek 39, minecraft 37, mes 20, incendium 12, goety 10 |
| blast_furnace | 157 | 89 | trek 43, tlc 20, incendium 18, nova_structures 15, minecraft 13, create_ltab 13 |
| anvil | 137 | 48 | trek 89, mvs 25, incendium 8, betterstrongholds 3, betterdungeons 2, integrated_aether 2 |
| smithing_table | 121 | 91 | trek 42, nova_structures 26, minecraft 14, incendium 13, betterdungeons 6, betterstrongholds 4 |
| cartography_table | 111 | 101 | trek 29, minecraft 24, nova_structures 21, create_ltab 8, integrated_aether 6, terralith 5 |
| fletching_table | 97 | 68 | trek 41, nova_structures 19, minecraft 11, incendium 8, terralith 7, create_ltab 3 |
| stonecutter | 89 | 73 | trek 23, nova_structures 19, minecraft 11, incendium 10, mvs 5, tlc 5 |
| damaged_anvil | 51 | 44 | trek 16, create_ltab 13, incendium 6, minecraft 3, mvs 2, terralith 2 |
| crafter | 49 | 10 | mes 48, nova_structures 1 |
| enchanting_table | 26 | 26 | trek 8, minecraft 6, incendium 3, neovitae 2, tlc 2, additionalstructures 1 |
| chipped_anvil | 12 | 12 | additionalstructures 2, create_ltab 2, tlc 2, incendium 1, mes 1, terralith 1 |

Context blocks (not targets): lectern 257, cauldron 162, water_cauldron 197, lava_cauldron 45, barrel 3341, composter 219, bell 87

### Placements by namespace (all targets, top 15)

| Namespace | Placements |
|---|---:|
| trek | 994 |
| nova_structures | 513 |
| minecraft | 349 |
| mvs | 290 |
| incendium | 159 |
| tlc | 135 |
| create_ltab | 124 |
| terralith | 102 |
| mes | 72 |
| neovitae | 53 |
| explorify | 41 |
| goety | 36 |
| alexscaves | 27 |
| additionalstructures | 26 |
| irons_spellbooks | 25 |

### Top 20 templates by target placements

| Template | Kind | Size | Placements | Stations |
|---|---|---|---:|---|
| `trek:overworld/rare/villager_island` | village/town | 53x49x54 | 66 | crafting_table 29, smithing_table 18, anvil 12, cartography_table 2, fletching_table 1, grindstone 1, damaged_anvil 1, blast_furnace 1, brewing_stand 1 |
| `trek:village/jungle/jungle_village_1` | village/town | 21x20x18 | 47 | loom 44, blast_furnace 1, furnace 1, smoker 1 |
| `trek:village/jungle/jungle_village_10` | village/town | 18x20x21 | 47 | loom 44, blast_furnace 1, furnace 1, smoker 1 |
| `trek:overworld/rare/villager_castle` | village/town | 75x56x65 | 44 | furnace 17, brewing_stand 7, blast_furnace 5, anvil 4, smoker 4, grindstone 3, fletching_table 2, damaged_anvil 1, enchanting_table 1 |
| `trek:overworld/rare/pillager_mansion` | castle/fort/keep (jigsaw) | 33x37x42 | 43 | anvil 10, crafting_table 7, grindstone 7, stonecutter 5, furnace 4, brewing_stand 4, smoker 2, blast_furnace 2, smithing_table 1, enchanting_table 1 |
| `trek:village/jungle/jungle_village_16` | village/town | 15x15x12 | 40 | loom 40 |
| `trek:overworld/medium/birch_trade` | other (jigsaw) | 80x68x25 | 32 | anvil 29, grindstone 2, crafting_table 1 |
| `trek:village/jungle/jungle_village_5` | village/town | 11x15x11 | 29 | loom 22, crafting_table 7 |
| `trek:village/jungle/jungle_village_8` | village/town | 11x15x10 | 29 | loom 22, crafting_table 7 |
| `tlc:lost_castle/castle_bl` | castle/fort/keep (jigsaw) | 48x48x40 | 28 | smoker 16, furnace 7, blast_furnace 4, crafting_table 1 |
| `incendium:sanctum/top` | castle/fort/keep (jigsaw) | 125x62x113 | 26 | crafting_table 8, smoker 6, loom 2, stonecutter 2, furnace 2, brewing_stand 2, anvil 1, damaged_anvil 1, grindstone 1, enchanting_table 1 |
| `tlc:lost_castle/castle_tm` | castle/fort/keep (jigsaw) | 48x48x24 | 26 | smoker 12, furnace 11, crafting_table 3 |
| `trek:overworld/very_rare/coves/coves_2` | other (jigsaw) | 91x104x97 | 23 | anvil 11, fletching_table 5, crafting_table 4, blast_furnace 2, smithing_table 1 |
| `trek:overworld/rare/sunken_city` | other (jigsaw) | 48x44x48 | 22 | furnace 12, crafting_table 6, brewing_stand 2, grindstone 1, enchanting_table 1 |
| `trek:overworld/very_rare/floating_farm_large/up_5` | house (standalone) (jigsaw) | 47x41x47 | 20 | crafting_table 19, blast_furnace 1 |
| `tlc:lost_castle/castle_br` | castle/fort/keep (jigsaw) | 45x48x40 | 19 | grindstone 18, enchanting_table 1 |
| `tlc:lost_castle/castle_mr` | castle/fort/keep (jigsaw) | 44x48x47 | 17 | grindstone 11, stonecutter 3, crafting_table 2, chipped_anvil 1 |
| `trek:overworld/rare/mushroom_island` | other (jigsaw) | 90x75x80 | 17 | crafting_table 7, grindstone 5, smithing_table 1, loom 1, cartography_table 1, smoker 1, blast_furnace 1 |
| `trek:overworld/very_rare/floating_farm_large/up_3` | house (standalone) (jigsaw) | 47x35x47 | 17 | crafting_table 17 |
| `trek:overworld/medium/plains_cottage` | house (standalone) (jigsaw) | 36x26x44 | 16 | loom 4, brewing_stand 4, stonecutter 2, crafting_table 1, smithing_table 1, anvil 1, grindstone 1, smoker 1, furnace 1 |

### Template kinds

| Kind | Templates | Placements |
|---|---:|---:|
| village/town | 269 | 762 |
| house (standalone) (jigsaw) | 190 | 500 |
| castle/fort/keep (jigsaw) | 154 | 657 |
| outpost/tower/camp (jigsaw) | 93 | 261 |
| other (jigsaw) | 89 | 377 |
| other (single piece) | 78 | 138 |
| ruin (jigsaw) | 55 | 79 |
| dungeon/stronghold (jigsaw) | 34 | 78 |
| house (standalone) | 25 | 41 |
| outpost/tower/camp | 22 | 43 |
| ruin | 18 | 38 |
| dungeon/stronghold | 17 | 70 |
| castle/fort/keep | 12 | 24 |

## 2. Context classes (roofed placements by room contents; unroofed ones are outdoor/ruin)

| Block | smithy | kitchen | library | apothecary | workshop | textile | cartographer | outdoor/ruin | other |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| crafting_table | 15 | 48 | 12 | 12 | 344 | 3 | 1 | 154 | 0 |
| furnace | 65 | 84 | 15 | 10 | 137 | 22 | 1 | 64 | 103 |
| loom | 1 | 24 | 13 | 2 | 0 | 206 | 1 | 106 | 0 |
| smoker | 24 | 162 | 2 | 12 | 23 | 16 | 0 | 40 | 0 |
| grindstone | 198 | 13 | 2 | 0 | 5 | 16 | 0 | 35 | 0 |
| brewing_stand | 5 | 19 | 3 | 102 | 4 | 3 | 0 | 91 | 0 |
| blast_furnace | 115 | 15 | 0 | 0 | 5 | 2 | 0 | 20 | 0 |
| anvil | 81 | 3 | 0 | 1 | 0 | 2 | 0 | 50 | 0 |
| smithing_table | 65 | 2 | 0 | 1 | 6 | 12 | 0 | 35 | 0 |
| cartography_table | 4 | 3 | 5 | 0 | 1 | 5 | 65 | 28 | 0 |
| fletching_table | 1 | 9 | 0 | 1 | 66 | 1 | 0 | 19 | 0 |
| stonecutter | 7 | 10 | 1 | 0 | 44 | 4 | 0 | 23 | 0 |
| damaged_anvil | 23 | 0 | 2 | 0 | 5 | 0 | 0 | 21 | 0 |
| crafter | 15 | 0 | 0 | 0 | 24 | 0 | 0 | 10 | 0 |
| enchanting_table | 1 | 0 | 8 | 1 | 0 | 0 | 0 | 16 | 0 |
| chipped_anvil | 5 | 1 | 0 | 0 | 0 | 0 | 0 | 6 | 0 |

### Decor use (stations placed as ornament, not a work place)

| Block | work place | other |
|---|---:|---|
| crafting_table | 357 | embedded (no open face) 146, building material (run of the same block) 72, on a stair, wall, fence or hopper (ornament) 10, nothing under it 4 |
| furnace | 303 | building material (run of the same block) 88, embedded (no open face) 85, on a stair, wall, fence or hopper (ornament) 18, nothing under it 7 |
| loom | 125 | building material (run of the same block) 122, nothing under it 61, embedded (no open face) 43, on a stair, wall, fence or hopper (ornament) 2 |
| smoker | 175 | embedded (no open face) 54, building material (run of the same block) 41, on a stair, wall, fence or hopper (ornament) 5, nothing under it 4 |
| grindstone | 82 | grindstone on ceiling 118, grindstone on wall 45, embedded (no open face) 20, on a stair, wall, fence or hopper (ornament) 4 |
| brewing_stand | 118 | on a stair, wall, fence or hopper (ornament) 60, embedded (no open face) 49 |
| blast_furnace | 81 | building material (run of the same block) 36, embedded (no open face) 33, on a stair, wall, fence or hopper (ornament) 7 |
| anvil | 59 | embedded (no open face) 32, on a stair, wall, fence or hopper (ornament) 27, building material (run of the same block) 19 |
| smithing_table | 81 | embedded (no open face) 33, building material (run of the same block) 6, on a stair, wall, fence or hopper (ornament) 1 |
| cartography_table | 82 | embedded (no open face) 28, on a stair, wall, fence or hopper (ornament) 1 |
| fletching_table | 70 | embedded (no open face) 26, on a stair, wall, fence or hopper (ornament) 1 |
| stonecutter | 68 | embedded (no open face) 13, building material (run of the same block) 4, on a stair, wall, fence or hopper (ornament) 4 |
| damaged_anvil | 46 | embedded (no open face) 5 |
| crafter | 15 | on a stair, wall, fence or hopper (ornament) 33, embedded (no open face) 1 |
| enchanting_table | 21 | embedded (no open face) 5 |
| chipped_anvil | 11 | embedded (no open face) 1 |

## 3. Fit

### Floor stamps: air / carve / merge / no-fit (blocked, unsupported, out of bounds or void)

air: every extra cell is placed air with a block under it. carve: one or more cells hold decor (see REPORT). merge: one or more cells hold another target station, so the two would fold into one multiblock.

| Block | n | pair | row3 | corner | bench2x2 |
|---|---:|---|---|---|---|
| crafting_table | 589 | 279 / 51 / 116 / 143 (136b 2u 5o) | 211 / 51 / 41 / 286 (259b 2u 25o) | 120 / 15 / 113 / 341 (323b 2u 16o) | 112 / 16 / 95 / 366 (329b 2u 35o) |
| furnace | 501 | 278 / 36 / 122 / 65 (65b 0u 0o) | 184 / 71 / 65 / 181 (181b 0u 0o) | 45 / 29 / 151 / 276 (275b 0u 1o) | 41 / 29 / 145 / 286 (280b 0u 6o) |
| loom | 353 | 82 / 6 / 69 / 196 (196b 0u 0o) | 48 / 14 / 52 / 239 (238b 0u 1o) | 19 / 4 / 23 / 307 (306b 0u 1o) | 17 / 4 / 23 / 309 (269b 36u 4o) |
| smoker | 279 | 153 / 10 / 80 / 36 (36b 0u 0o) | 114 / 17 / 37 / 111 (111b 0u 0o) | 40 / 5 / 50 / 184 (180b 0u 4o) | 34 / 3 / 49 / 193 (184b 0u 9o) |
| grindstone | 269 | 101 / 9 / 5 / 154 (67b 82u 5o) | 67 / 17 / 11 / 174 (87b 82u 5o) | 53 / 6 / 5 / 205 (114b 83u 8o) | 49 / 6 / 5 / 209 (106b 84u 19o) |
| brewing_stand | 227 | 135 / 15 / 10 / 67 (41b 3u 23o) | 94 / 20 / 12 / 101 (74b 4u 23o) | 62 / 8 / 1 / 156 (119b 12u 25o) | 56 / 10 / 1 / 160 (102b 12u 46o) |
| blast_furnace | 157 | 83 / 5 / 43 / 26 (26b 0u 0o) | 66 / 3 / 43 / 45 (44b 1u 0o) | 22 / 0 / 33 / 102 (101b 1u 0o) | 21 / 0 / 31 / 105 (102b 1u 2o) |
| anvil | 137 | 33 / 15 / 30 / 59 (45b 8u 6o) | 24 / 10 / 27 / 76 (58b 8u 10o) | 18 / 1 / 10 / 108 (78b 24u 6o) | 17 / 0 / 8 / 112 (77b 28u 7o) |
| smithing_table | 121 | 65 / 2 / 16 / 38 (33b 0u 5o) | 46 / 3 / 9 / 63 (56b 0u 7o) | 22 / 0 / 17 / 82 (74b 0u 8o) | 19 / 3 / 15 / 84 (73b 0u 11o) |
| cartography_table | 111 | 62 / 9 / 1 / 39 (39b 0u 0o) | 46 / 7 / 3 / 55 (54b 0u 1o) | 24 / 6 / 2 / 79 (78b 0u 1o) | 24 / 5 / 2 / 80 (75b 0u 5o) |
| fletching_table | 97 | 64 / 3 / 1 / 29 (27b 0u 2o) | 47 / 1 / 0 / 49 (47b 0u 2o) | 29 / 1 / 2 / 65 (63b 0u 2o) | 28 / 1 / 3 / 65 (61b 0u 4o) |
| stonecutter | 89 | 61 / 6 / 5 / 17 (16b 0u 1o) | 46 / 4 / 3 / 36 (35b 0u 1o) | 20 / 5 / 13 / 51 (50b 0u 1o) | 18 / 4 / 13 / 54 (53b 0u 1o) |
| damaged_anvil | 51 | 36 / 3 / 2 / 10 (10b 0u 0o) | 30 / 4 / 2 / 15 (15b 0u 0o) | 17 / 3 / 7 / 24 (23b 1u 0o) | 16 / 1 / 6 / 28 (23b 2u 3o) |
| crafter | 49 | 12 / 0 / 0 / 37 (37b 0u 0o) | 9 / 0 / 0 / 40 (40b 0u 0o) | 0 / 0 / 0 / 49 (49b 0u 0o) | 0 / 0 / 0 / 49 (48b 0u 1o) |
| enchanting_table | 26 | 18 / 0 / 0 / 8 (1b 2u 5o) | 16 / 2 / 0 / 8 (1b 2u 5o) | 16 / 0 / 0 / 10 (3b 2u 5o) | 15 / 1 / 0 / 10 (3b 2u 5o) |
| chipped_anvil | 12 | 9 / 0 / 1 / 2 (2b 0u 0o) | 9 / 0 / 1 / 2 (2b 0u 0o) | 4 / 0 / 3 / 5 (5b 0u 0o) | 4 / 0 / 3 / 5 (5b 0u 0o) |

### Shaft and kiln stamps: air / fit (air or full block to brick over) / carve / no-fit

| Block | n | shaft (column open) | shaft_roof (column may punch a ceiling) | kiln3 (centred) | kiln3_floor (hatch at floor) |
|---|---:|---|---|---|---|
| crafting_table | 589 | - / 23 / 12 / 554 | 9 / 31 / 21 / 528 | 0 / 54 / 15 / 520 | 6 / 46 / 18 / 519 |
| furnace | 501 | - / 8 / 10 / 483 | 0 / 35 / 17 / 449 | 0 / 22 / 10 / 469 | 1 / 34 / 6 / 460 |
| loom | 353 | - / 1 / 2 / 350 | 0 / 3 / 3 / 347 | 0 / 14 / 6 / 333 | 0 / 11 / 7 / 335 |
| smoker | 279 | - / 10 / 4 / 265 | 4 / 8 / 6 / 261 | 0 / 23 / 0 / 256 | 0 / 17 / 0 / 262 |
| grindstone | 269 | - / 11 / 4 / 254 | 6 / 29 / 6 / 228 | 0 / 31 / 21 / 217 | 13 / 32 / 14 / 210 |
| brewing_stand | 227 | - / 23 / 3 / 201 | 15 / 19 / 7 / 186 | 0 / 14 / 2 / 211 | 45 / 16 / 12 / 154 |
| blast_furnace | 157 | - / 4 / 2 / 151 | 1 / 7 / 4 / 145 | 0 / 9 / 0 / 148 | 2 / 7 / 1 / 147 |
| anvil | 137 | - / 4 / 5 / 128 | 4 / 0 / 7 / 126 | 0 / 5 / 1 / 131 | 6 / 3 / 8 / 120 |
| smithing_table | 121 | - / 9 / 2 / 110 | 5 / 8 / 2 / 106 | 0 / 15 / 4 / 102 | 5 / 13 / 4 / 99 |
| cartography_table | 111 | - / 1 / 12 / 98 | 1 / 7 / 12 / 91 | 0 / 9 / 12 / 90 | 0 / 5 / 15 / 91 |
| fletching_table | 97 | - / 4 / 3 / 90 | 3 / 4 / 5 / 85 | 0 / 7 / 3 / 87 | 4 / 5 / 2 / 86 |
| stonecutter | 89 | - / 15 / 0 / 74 | 14 / 6 / 0 / 69 | 0 / 19 / 4 / 66 | 4 / 13 / 6 / 66 |
| damaged_anvil | 51 | - / 4 / 3 / 44 | 0 / 6 / 3 / 42 | 0 / 8 / 4 / 39 | 6 / 3 / 4 / 38 |
| crafter | 49 | - / 0 / 3 / 46 | 0 / 6 / 6 / 37 | 0 / 6 / 6 / 37 | 0 / 12 / 9 / 28 |
| enchanting_table | 26 | - / 4 / 0 / 22 | 2 / 2 / 0 / 22 | 0 / 13 / 1 / 12 | 5 / 7 / 0 / 14 |
| chipped_anvil | 12 | - / 3 / 0 / 9 | 1 / 2 / 0 / 9 | 0 / 1 / 0 / 11 | 0 / 1 / 0 / 11 |

Shaft parts (column above the station; 8-cell walls around it):

| Block | column air | column carve | column out/void | column blocked | walls air | walls fit | walls carve | walls blocked | walls out/void |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| crafting_table | 118 | 22 | 163 | 286 | 10 | 40 | 14 | 318 | 207 |
| furnace | 71 | 14 | 73 | 343 | 0 | 42 | 17 | 321 | 121 |
| loom | 102 | 10 | 13 | 228 | 0 | 3 | 3 | 318 | 29 |
| smoker | 57 | 9 | 43 | 170 | 4 | 13 | 8 | 192 | 62 |
| grindstone | 29 | 4 | 27 | 209 | 6 | 33 | 9 | 174 | 47 |
| brewing_stand | 61 | 3 | 65 | 98 | 15 | 20 | 6 | 108 | 78 |
| blast_furnace | 17 | 3 | 17 | 120 | 1 | 15 | 6 | 107 | 28 |
| anvil | 13 | 4 | 48 | 72 | 9 | 5 | 1 | 55 | 67 |
| smithing_table | 35 | 5 | 30 | 51 | 5 | 8 | 2 | 62 | 44 |
| cartography_table | 22 | 16 | 32 | 41 | 1 | 7 | 12 | 62 | 29 |
| fletching_table | 18 | 5 | 26 | 48 | 4 | 6 | 2 | 60 | 25 |
| stonecutter | 32 | 1 | 6 | 50 | 14 | 6 | 0 | 59 | 10 |
| damaged_anvil | 17 | 1 | 10 | 23 | 0 | 6 | 3 | 30 | 12 |
| crafter | 9 | 0 | 1 | 39 | 0 | 6 | 6 | 36 | 1 |
| enchanting_table | 12 | 0 | 8 | 6 | 3 | 3 | 0 | 12 | 8 |
| chipped_anvil | 6 | 0 | 1 | 5 | 1 | 2 | 0 | 8 | 1 |

## 3b. Work places only (1694 of 3068 placements; decor and building-material uses left out)

Context classes:

| Block | n | smithy | kitchen | library | apothecary | workshop | textile | cartographer | outdoor/ruin | other |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| crafting_table | 357 | 13 | 26 | 6 | 9 | 215 | 3 | 1 | 84 | 0 |
| furnace | 303 | 33 | 54 | 4 | 8 | 96 | 10 | 1 | 43 | 54 |
| smoker | 175 | 10 | 102 | 1 | 8 | 10 | 15 | 0 | 29 | 0 |
| loom | 125 | 1 | 2 | 13 | 1 | 0 | 72 | 0 | 36 | 0 |
| brewing_stand | 118 | 2 | 6 | 1 | 59 | 1 | 1 | 0 | 48 | 0 |
| cartography_table | 82 | 2 | 2 | 5 | 0 | 1 | 5 | 48 | 19 | 0 |
| grindstone | 82 | 40 | 2 | 1 | 0 | 2 | 16 | 0 | 21 | 0 |
| blast_furnace | 81 | 51 | 13 | 0 | 0 | 3 | 2 | 0 | 12 | 0 |
| smithing_table | 81 | 36 | 2 | 0 | 1 | 4 | 11 | 0 | 27 | 0 |
| fletching_table | 70 | 0 | 8 | 0 | 0 | 47 | 1 | 0 | 14 | 0 |
| stonecutter | 68 | 5 | 9 | 1 | 0 | 33 | 4 | 0 | 16 | 0 |
| anvil | 59 | 31 | 2 | 0 | 1 | 0 | 0 | 0 | 25 | 0 |
| damaged_anvil | 46 | 20 | 0 | 2 | 0 | 5 | 0 | 0 | 19 | 0 |
| enchanting_table | 21 | 1 | 0 | 5 | 1 | 0 | 0 | 0 | 14 | 0 |
| crafter | 15 | 0 | 0 | 0 | 0 | 9 | 0 | 0 | 6 | 0 |
| chipped_anvil | 11 | 5 | 1 | 0 | 0 | 0 | 0 | 0 | 5 | 0 |

Floor stamps (air / carve / merge / no-fit):

| Block | n | pair | row3 | corner | bench2x2 |
|---|---:|---|---|---|---|
| crafting_table | 357 | 274 / 47 / 8 / 28 (28b 0u 0o) | 209 / 50 / 9 / 89 (87b 0u 2o) | 119 / 15 / 64 / 159 (157b 0u 2o) | 112 / 16 / 58 / 171 (167b 0u 4o) |
| furnace | 303 | 238 / 34 / 9 / 22 (22b 0u 0o) | 162 / 66 / 12 / 63 (63b 0u 0o) | 42 / 25 / 123 / 113 (113b 0u 0o) | 38 / 26 / 116 / 123 (123b 0u 0o) |
| smoker | 175 | 134 / 10 / 20 / 11 (11b 0u 0o) | 100 / 16 / 10 / 49 (49b 0u 0o) | 37 / 5 / 39 / 94 (94b 0u 0o) | 31 / 3 / 40 / 101 (100b 0u 1o) |
| loom | 125 | 79 / 5 / 5 / 36 (36b 0u 0o) | 47 / 14 / 6 / 58 (58b 0u 0o) | 19 / 3 / 22 / 81 (81b 0u 0o) | 17 / 3 / 22 / 83 (83b 0u 0o) |
| brewing_stand | 118 | 102 / 8 / 3 / 5 (1b 3u 1o) | 74 / 10 / 11 / 23 (18b 4u 1o) | 50 / 5 / 0 / 63 (52b 9u 2o) | 46 / 6 / 0 / 66 (55b 9u 2o) |
| cartography_table | 82 | 62 / 9 / 0 / 11 (11b 0u 0o) | 46 / 7 / 3 / 26 (26b 0u 0o) | 24 / 6 / 2 / 50 (50b 0u 0o) | 24 / 5 / 2 / 51 (51b 0u 0o) |
| grindstone | 82 | 77 / 2 / 1 / 2 (2b 0u 0o) | 53 / 4 / 6 / 19 (19b 0u 0o) | 45 / 1 / 5 / 31 (29b 1u 1o) | 41 / 1 / 5 / 35 (33b 1u 1o) |
| blast_furnace | 81 | 67 / 4 / 8 / 2 (2b 0u 0o) | 53 / 2 / 13 / 13 (12b 1u 0o) | 20 / 0 / 21 / 40 (39b 1u 0o) | 19 / 0 / 20 / 42 (41b 1u 0o) |
| smithing_table | 81 | 65 / 2 / 2 / 12 (12b 0u 0o) | 46 / 3 / 4 / 28 (27b 0u 1o) | 22 / 0 / 13 / 46 (45b 0u 1o) | 19 / 3 / 13 / 46 (45b 0u 1o) |
| fletching_table | 70 | 64 / 3 / 0 / 3 (2b 0u 1o) | 47 / 1 / 0 / 22 (21b 0u 1o) | 29 / 1 / 2 / 38 (37b 0u 1o) | 28 / 1 / 3 / 38 (37b 0u 1o) |
| stonecutter | 68 | 55 / 5 / 3 / 5 (5b 0u 0o) | 40 / 4 / 1 / 23 (23b 0u 0o) | 19 / 5 / 9 / 35 (35b 0u 0o) | 17 / 4 / 9 / 38 (38b 0u 0o) |
| anvil | 59 | 29 / 13 / 4 / 13 (6b 7u 0o) | 22 / 9 / 7 / 21 (14b 7u 0o) | 18 / 0 / 5 / 36 (28b 8u 0o) | 17 / 0 / 3 / 39 (27b 12u 0o) |
| damaged_anvil | 46 | 36 / 3 / 1 / 6 (6b 0u 0o) | 30 / 4 / 2 / 10 (10b 0u 0o) | 17 / 3 / 7 / 19 (18b 1u 0o) | 16 / 1 / 6 / 23 (20b 2u 1o) |
| enchanting_table | 21 | 18 / 0 / 0 / 3 (1b 2u 0o) | 16 / 2 / 0 / 3 (1b 2u 0o) | 16 / 0 / 0 / 5 (3b 2u 0o) | 15 / 1 / 0 / 5 (3b 2u 0o) |
| crafter | 15 | 12 / 0 / 0 / 3 (3b 0u 0o) | 9 / 0 / 0 / 6 (6b 0u 0o) | 0 / 0 / 0 / 15 (15b 0u 0o) | 0 / 0 / 0 / 15 (15b 0u 0o) |
| chipped_anvil | 11 | 9 / 0 / 1 / 1 (1b 0u 0o) | 9 / 0 / 1 / 1 (1b 0u 0o) | 4 / 0 / 3 / 4 (4b 0u 0o) | 4 / 0 / 3 / 4 (4b 0u 0o) |

Shaft and kiln stamps (air / fit / carve / no-fit):

| Block | n | shaft | shaft_roof | kiln3 | kiln3_floor |
|---|---:|---|---|---|---|
| crafting_table | 357 | - / 23 / 12 / 322 | 9 / 26 / 21 / 301 | 0 / 45 / 15 / 297 | 6 / 37 / 18 / 296 |
| furnace | 303 | - / 6 / 10 / 287 | 0 / 24 / 14 / 265 | 0 / 21 / 10 / 272 | 1 / 27 / 6 / 269 |
| smoker | 175 | - / 6 / 4 / 165 | 2 / 5 / 6 / 162 | 0 / 22 / 0 / 153 | 0 / 16 / 0 / 159 |
| loom | 125 | - / 1 / 2 / 122 | 0 / 1 / 3 / 121 | 0 / 9 / 6 / 110 | 0 / 5 / 7 / 113 |
| brewing_stand | 118 | - / 19 / 3 / 96 | 11 / 17 / 3 / 87 | 0 / 14 / 2 / 102 | 37 / 10 / 7 / 64 |
| cartography_table | 82 | - / 1 / 12 / 69 | 1 / 4 / 12 / 65 | 0 / 4 / 12 / 66 | 0 / 2 / 15 / 65 |
| grindstone | 82 | - / 8 / 4 / 70 | 4 / 6 / 6 / 66 | 0 / 15 / 4 / 63 | 11 / 6 / 6 / 59 |
| blast_furnace | 81 | - / 2 / 2 / 77 | 1 / 4 / 4 / 72 | 0 / 6 / 0 / 75 | 2 / 4 / 1 / 74 |
| smithing_table | 81 | - / 9 / 2 / 70 | 5 / 6 / 2 / 68 | 0 / 12 / 4 / 65 | 5 / 10 / 4 / 62 |
| fletching_table | 70 | - / 4 / 3 / 63 | 3 / 2 / 5 / 60 | 0 / 4 / 3 / 63 | 4 / 3 / 2 / 61 |
| stonecutter | 68 | - / 11 / 0 / 57 | 10 / 2 / 0 / 56 | 0 / 13 / 4 / 51 | 4 / 7 / 6 / 51 |
| anvil | 59 | - / 4 / 5 / 50 | 4 / 0 / 5 / 50 | 0 / 4 / 1 / 54 | 6 / 3 / 6 / 44 |
| damaged_anvil | 46 | - / 4 / 3 / 39 | 0 / 6 / 3 / 37 | 0 / 8 / 4 / 34 | 6 / 3 / 4 / 33 |
| enchanting_table | 21 | - / 4 / 0 / 17 | 2 / 2 / 0 / 17 | 0 / 13 / 1 / 7 | 5 / 7 / 0 / 9 |
| crafter | 15 | - / 0 / 3 / 12 | 0 / 3 / 6 / 6 | 0 / 6 / 6 / 3 | 0 / 3 / 9 / 3 |
| chipped_anvil | 11 | - / 3 / 0 / 8 | 1 / 2 / 0 / 8 | 0 / 1 / 0 / 10 | 0 / 1 / 0 / 10 |

Across work places: pair-or-better 1531, row3-or-bench 1291, not even a pair 163


## 5. Station clusters (stations within 4 of each other, one template), by distinct types

| Template | Kind | Size | Distinct | Count | Stations |
|---|---|---|---:|---:|---|
| `trek:overworld/common/mushroom_house` | house (standalone) (jigsaw) | 11x11x11 | 10 | 11 | blast_furnace 2, furnace 1, smoker 1, stonecutter 1, smithing_table 1, anvil 1, grindstone 1, cartography_table 1, loom 1, crafting_table 1 |
| `trek:overworld/medium/desert_ranch` | other (jigsaw) | 16x8x16 | 7 | 8 | blast_furnace 2, brewing_stand 1, smoker 1, crafting_table 1, smithing_table 1, damaged_anvil 1, stonecutter 1 |
| `neovitae:mini_dungeon/armoury` | dungeon/stronghold | 17x8x17 | 6 | 8 | furnace 2, anvil 2, blast_furnace 1, grindstone 1, crafting_table 1, smithing_table 1 |
| `trek:overworld/medium/plains_cottage` | house (standalone) (jigsaw) | 36x26x44 | 6 | 7 | stonecutter 2, furnace 1, smoker 1, loom 1, anvil 1, smithing_table 1 |
| `create_ltab:not__junos_house` | house (standalone) (jigsaw) | 18x11x14 | 5 | 6 | blast_furnace 2, smoker 1, anvil 1, crafting_table 1, smithing_table 1 |
| `mvs:1_21_0/houses/tall_house` | house (standalone) (jigsaw) | 19x21x26 | 5 | 6 | furnace 2, blast_furnace 1, grindstone 1, damaged_anvil 1, crafting_table 1 |
| `mvs:1_21_4/houses/tall_house` | house (standalone) (jigsaw) | 19x21x26 | 5 | 6 | furnace 2, blast_furnace 1, grindstone 1, damaged_anvil 1, crafting_table 1 |
| `trek:village/jungle/jungle_village_1` | village/town | 21x20x18 | 4 | 6 | loom 3, smoker 1, furnace 1, blast_furnace 1 |
| `trek:village/jungle/jungle_village_10` | village/town | 18x20x21 | 4 | 6 | loom 3, smoker 1, furnace 1, blast_furnace 1 |
| `minecraft:pillager_outpost/pillager_watchtower` | outpost/tower/camp (jigsaw) | 15x25x15 | 4 | 5 | fletching_table 2, smoker 1, crafting_table 1, cartography_table 1 |
| `trek:overworld/medium/explorer_cabin` | house (standalone) (jigsaw) | 30x22x28 | 4 | 5 | crafting_table 2, furnace 1, smoker 1, anvil 1 |
| `additionalstructures:nether_villager_house_1` | village/town | 7x6x7 | 4 | 4 | furnace 1, chipped_anvil 1, cartography_table 1, crafting_table 1 |
| `create_ltab:dark_forest/dark_forest_house_2` | house (standalone) (jigsaw) | 13x21x14 | 4 | 4 | furnace 1, damaged_anvil 1, stonecutter 1, crafting_table 1 |
| `trek:overworld/medium/ruine_bateaux` | ruin (jigsaw) | 16x17x30 | 4 | 4 | blast_furnace 1, grindstone 1, crafting_table 1, smithing_table 1 |
| `trek:overworld/medium/square_tower` | outpost/tower/camp (jigsaw) | 15x30x15 | 4 | 4 | enchanting_table 1, grindstone 1, damaged_anvil 1, smithing_table 1 |
