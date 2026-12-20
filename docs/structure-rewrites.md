# Structure rewrites: removed blocks out of structures

Ian, 2026-12-02: "Furnaces and crafting benches as well (and other blocks we've removed as well) should not appear in
structures either and be more finetuned." This is the second half of that day's structure pass. The first half, decor
stand-ins (trapdoor railings, fence-post tables, stair chairs, shutters, log straps), is Exile Wilderness's structure
motifs: `docs/worldgen.md`, "Structure motifs", #1864.

## How it works

Every structure piece from any mod passes through Exile Core's `world/rewrite/StructureRewrites` as it is placed
(`mixin/world/StructureRewriteMixin`, a return-value modifier on `StructureTemplate.processBlockInfos`, after the
piece's own processors and before the decor motifs). No template is edited. Only pieces placed into a world are
rewritten; a Create schematic or a Ponder scene keeps its blocks. It runs in two steps:

1. **Swaps.** A block the ledger cuts, merges or hides becomes the block that replaced it, keeping every property the
   two share (facing, axis, half, lit). A swapped container keeps its loot when the new block holds items too (a cut
   mod's chest becomes a chest with the same loot table). The table is generated:
   `data/exile_core/exile/structure_rewrites/ledger.json`, from `tools/structures/gen_ledger_swaps.py`.
2. **Stations**, from `stations.json`, in order. A cut work station becomes the pack's own, chosen by the building
   around it (the blocks within 2 of it in the same piece):

| Placed by the structure | Becomes | Chosen by |
|---|---|---|
| `minecraft:crafting_table` | `exile_core:<wood>_crafting_stump` | the building's most common wood that has a stump; oak if none |
| a furnace (`#exile_core:retired_furnaces`) within 4 of an anvil, grindstone, smithing table or lava (`#exile_core:structure_rewrites/smithy`) | `exile_core:blast_furnace` (the hearth) | the smithy around it |
| `minecraft:blast_furnace` | `exile_core:blast_furnace` | always |
| any other furnace | a Candlelight stove of the stone around it (cobblestone, stone bricks, sandstone, deepslate, granite, basalt and blackstone, mud, quartz, red nether bricks, end stone, bamboo) | the most common stone; Farmer's Delight's stove when there is none (a plank or terracotta house) |
| `minecraft:brewing_stand` | `exile_core:alchemy_bench` | always |

Cauldrons (plain, water, lava, powder snow) become `exile_core:cauldron` through the ledger swaps.

### Since 2026-12-05: every vanilla work block, as multiblocks

Ian, 2026-12-05: no vanilla work block in world generation; structures build the pack's stations as multiblocks, and
where one doesn't fit, "rework the structure altogether" (docs/plans/multiblock-upgrades.md,
docs/progression/design-calls-upgrades.md). A rule may carry `stamps`, tried before its single blocks
(`world/rewrite/Stamp`): a multiblock written with the station's front to the south, its cell `[0, 0, 0]` where the
station stood. It turns to the side that disturbs the building least (air free, a void cell 1, masonry 1, a solid block 4),
never takes a guarded block (`#exile_core:structure_rewrites/guarded`, any block entity, any other station), never
leaves the piece's box, and fills the floor under ground cells that would stand on air.

| Placed by the structure | Stamp first | Then |
|---|---|---|
| `minecraft:crafting_table` | carpenter's corner: the stump and a sawhorse | the stump |
| a smithy's furnace, `minecraft:blast_furnace` | the bloomery: the hearth under a 3-high brick shaft, open on top (`max_cost` 12) | the hearth |
| a kitchen's furnace (`near` `#exile_core:structure_rewrites/kitchen`, radius 4) | a kitchen counter: the stove between a cook's table and a prep table, folding in the furnaces and smokers beside it; else the stove and a cook's table | the stove |
| any other furnace | a cooking corner: the stove and a prep table | the stove |
| `minecraft:brewing_stand` | the apothecary: the Alchemy bench and a cauldron | the bench |
| `minecraft:smoker` | a kitchen counter around Let's Do Smoker's smoking station, folding in its neighbours; else the station and a cook's table | the smoking station |
| anvils, `minecraft:smithing_table` | — | `tconstruct:tinkers_anvil` (stations.json) |
| `minecraft:grindstone` | — | the Tinker Station (a stump without Tinkers) |
| `minecraft:fletching_table` | — | `exile_core:arrow_rack` |
| `minecraft:stonecutter`, `minecraft:loom` | — | Chipped's mason table, loom table |
| `minecraft:cartography_table` | — | a Handcrafted desk of the building's wood |
| `minecraft:enchanting_table` | a study: the Arcana bench with three bookshelves behind | the bench |
| `amendments:cauldron_hack` (Moonlight's village cauldrons) | — | `exile_core:cauldron` |

Townsfolk trades whose vanilla job block this removes work at these stations (`exile_commons/world/WorkSitePois`).
**The census (2026-12-05).** All 417 jars and vanilla: 10,646 templates, 1,056 of them placing a vanilla work block,
3,068 placements. By block: crafting table 589, furnace 501, loom 353, smoker 279, grindstone 269, brewing stand
227, blast furnace 157, anvil 137, smithing table 121, cartography table 111, fletching table 97, stonecutter 89,
damaged anvil 51, crafter 49, enchanting table 26, chipped anvil 12. By mod: Trek 994, Nova Structures 513, vanilla
349, MVS 290, Incendium 159, TLC 135, Create LTAB 124.

- **45% are decor, not work places** (1,374): runs of one block used as building material (388; Trek's jungle
  villages stand on rings of 122 looms), blocks with no open face (574), blocks on stairs, walls or fences (173),
  grindstones hung from walls and ceilings (163), blocks over air (76). A stamp skips these (`Stamp.workPlace`), so
  they take the rule's single block.
- **Work places** (1,694) sit in castles (400), villages (364), lone houses (351), outposts (173), dungeons (99) and
  ruins (41), across 791 templates; the top 100 hold only 38%, so the runtime stamp carries the bulk. Rooms read
  clearly: crafting tables in workshops, smokers in kitchens, brewing stands in apothecaries, looms in textile rooms.
- **Fit:** a two-block stamp fits 90% of work places, a three-block row or 2x2 bench 76%. The bloomery's shaft fits
  16 of 303 furnaces and 4 of 81 blast furnaces (38 and 9 if it may break the ceiling), a 3x3x3 kiln about 10%. A
  stamp may carve at most `max_cost` (default 8, two solid blocks; the study 12, bookshelves into the wall behind), so
  a shaft that would tear through a building falls back to the hearth.
- Vanilla villages need no hand rework: of 108 work places, 102 take a pair and 84 a row.

- **By room class** (roofed work places, keywords within 3 blocks): crafting tables sit in workshops (215 of 357, 84
  outdoors), smokers in kitchens (102 of 175), brewing stands in apothecaries (59 of 118), looms in textile rooms (72
  of 125). Furnaces split: workshop 96, kitchen 54, smithy 33, other 54, outdoor 43. 123 furnace and 39 smoker
  corners fit only by folding in a neighbouring station (rows of furnaces, stove-and-smoker counters).

| Class | Stamp | Fit in the census (work places) |
|---|---|---|
| workshop | carpenter's corner (pair) | 329 of 357 crafting tables take a pair, 268 a row3 |
| kitchen | counter (row3) folding in neighbours, then a pair | smokers 126 of 175 row3 or merge |
| smithy | bloomery (shaft) | blast furnaces 4 of 81 shaft in place, 9 through the roof; 68 of 81 a row3 |
| apothecary | bench and cauldron (pair) | 113 of 118 |
| library | study (bench, three shelves behind) | 16 of 21 enchanting tables |

**Tuned from the census (#2418, 2026-12-07).** Not rerun: the scan above is of the same 417 jars, and the machine was
at load ~300. What changed in `Stamp` and `stations.json`:

- *Masonry is cheap.* A full block laid over a full block (bricks into a wall, a bookshelf into the wall behind) costs
  1, not 4: the wall stays a wall. Carving a block to air, or a part over a non-full block, still costs 4. The bloomery
  may carve up to 12 (its shaft opens the ceiling: the census found 9 of 81 blast furnaces fit only that way); the
  study is back to the default 8, since its shelves going into a wall now cost 3.
- *Kitchens fold their runs.* A stamp's `absorbs` names stations of the same room it may build over: such a cell costs
  nothing and claims the station, so a kitchen's run of furnaces and smokers becomes counters, not 8 to 11 stoves (the
  TLC lost castle). The kitchen counter and the smoker's counter absorb `#exile_core:retired_furnaces` and smokers.
- *Shapes per room class.* A furnace near a kitchen block (`#exile_core:structure_rewrites/kitchen`: smokers,
  cauldrons, Farmer's Delight's cutting board, pot, skillet and basket) takes the counter, else a stove and a cook's
  table; a furnace anywhere else takes a cooking corner (stove and prep table), never a three-wide counter in a
  workshop; a smithy's takes the bloomery. The smoker takes its counter, else a pair.

Left in [#2418](https://github.com/cybersicilian/exilecraft/issues/2418): hand reworks in a data pack of the crowded
templates the census names (smithies such as `incendium:castle/rooms/2x1/blacksmith`,
`neovitae:mini_dungeon/armoury`; one-of-everything rooms such as `trek:overworld/common/mushroom_house`;
`trek:overworld/rare/pillager_mansion`, `goety:dark_manor/dark_manor`).

**Hand reworks (#2621, 2026-12-07; written, not seen in a game).** `tools/structures/nbt_patch.py` reads a template
keeping every tag's type, order and bytes and changes only the cells named; `python3 tools/structures/nbt_patch.py
roundtrip <jar>...` re-encodes every template unchanged (1,689 templates in the Incendium, Goety, Neo Vitae and Trek
jars: every NBT payload byte-identical). `tools/structures/station_rework.py` writes the five named reworks into
`datapacks/exile-world/data/<mod>/structure/` from the client's jars and checks that no cell it did not name changed:
the Incendium blacksmith and the Neo Vitae armoury each fold into one bloomery (hearth, brick shaft) with the smithy's
anvil and tinker station; the Trek mushroom house into one kitchen counter and a crafting stump; the pillager mansion's
kitchen run and two tool racks and the dark manor's weaving room and kitchen into one counter, set or loom table each,
their other stations left to the runtime stamp. Round 2 (2026-12-07) adds the rest of the census list the same way:
bloomeries in MVS's tall house (both versions), the D&T illager mansion's room 22, Trek's desert ranch and Terralith's
villager outpost; a hearth without a formed shaft where a toolbox or a low roof is in the way (Create LTAB's
not-Juno's house, the nether villager house); stove and workshop rows in Trek's plains cottage and explorer cabin;
the cryostasis chamber's floor inlay of smithing tables back to chiseled blackstone; and one counter per kitchen set
(TLC's lost castle top middle and middle left, Nova's two donjon rooms, Create LTAB's birch house 3), the rest of each
run crates. Twenty templates in all; `station_rework.py --check` passes on every one. The full
report, definitions and tables: [structures/station-census.md](structures/station-census.md); the scripts in
`tools/structures/station_census/` rebuild it (`collect.py` then `stations_census.py`).

**Outside templates.** Code-built pieces (YUNG's mineshaft rooms, Twilight Forest's Dark Tower and Knight
Stronghold) place blocks one by one through `StructurePiece.placeBlock`, so `mixin/world/StructurePieceRewriteMixin`
passes each through `StructureRewrites.rewriteOne`: the swaps and the first plain station rule (no stamps, no `near`).
Artifacts' underground campsite is a feature: `datapacks/exile-world/data/artifacts/worldgen/configured_feature/
campsite.json` gives it stumps, Chipped tables, stone stoves and the clay cauldron. The pack's own builders
(capitals, landmarks, the Foundry, the Emporium) and Twilight's Lich Tower markers place blocks directly: [#2417](https://github.com/cybersicilian/exilecraft/issues/2417).
Vanilla's mineshafts and strongholds place no work block; its swamp hut does, but it is switched off.

## Loot holds

Since 2026-12-11 (Ian: "make sure they don't provide an undue storage boon"), nothing a structure places is storage:
`world/rewrite/LootHolds` turns every container a template places into a **find** (a nailed crate, tied sack, sealed
urn or iron-bound coffer, per player and take-only, breaking into rubble) or a **fixture** (storage furniture placed
empty, which never drops itself). The whole rule, the looks and the builders that use it: [loot-finds.md](loot-finds.md).
Before, it turned loot containers Lootr couldn't take into vanilla stand-ins for Lootr (2026-12-07); Lootr is now only
the backstop for code-built pieces and trapped chests.

## What the swaps leave alone

`gen_ledger_swaps.py` keeps a row out when:

- its replacement is not one registered block (a mechanism, a tag, several blocks, "see the specific rows");
- the block works where structures put it: pistons, sticky pistons, observers, dispensers, droppers and crafters in
  temple traps; spawners, trial spawners and vaults; jigsaws, structure blocks and voids, barriers, bedrock, light;
  infested stone; portals; locked and boss-door dungeon blocks; copycats, whose look is their block entity (`DENY`);
- the replacement would break it in place (`WRONG_IN_PLACE`, each with its reason): Supplementaries' sack and Twilight's
  keepsake casket hold loot; a cannon mount is not a cannon; Create's experience block would become a fluid; an
  imbuement chamber would become a working mana pool; a pulley would become a rope pulley needing rotation;
  Naturalist's knapsacks hold their contents; Twilight's uncrafting table would become a crushing wheel;
- a station rule places it by context instead (`CURATED`: crafting tables, furnaces, brewing stands).

The 2026-12-02 scan (10,676 templates from the client's 417 jars plus vanilla 1.21.1) found 61 of the 1,543 swaps in
use; the largest: Goety's end stone tiles and pine set, waxed copper bulbs and redstone lamps (to the industrial
lamp, lit kept), Legendary Monsters' diorite pillars, Terramity's stone tiles, Iron's Spellbooks' book stacks, vanilla
cauldrons. Stations: 630 crafting tables, 548 furnaces, 258 blast furnaces and 231 brewing stands.

## Changing it

- **A ledger change** (a new cut or merge): rerun the generator; it needs the block ids of the client's jars.

```bash
python3 -I tools/decor/block_ids.py pack-run/client/mods /tmp/blocks.json
python3 -I tools/structures/gen_ledger_swaps.py "$PWD" /tmp/blocks.json --report /tmp/templates.pkl
```

  `--report` lists how often structures place each swapped block; the pickle comes from
  `python3 -I tools/structures/census.py pack-run/client/mods --save /tmp/templates.pkl`, which also counts the decor
  motifs.
- **A station or a choice of replacement**: edit `stations.json`. `to` is tried in order; `{wood}` and `{material}`
  fill from the building (see `world/rewrite/Rule`); `near` and `radius` limit a rule to a setting. Any datapack can
  add a file under `exile/structure_rewrites/`.

## Notes

- Stations found in structures are found loot, as vanilla villages' smithing tables were (soft gates): a village
  kitchen may hand an Act 0 player a Farmer's Delight stove (Act 1), a smithy a blast furnace hearth (Act 1).
- Positions are the world's, states the template's until placement mirrors and rotates them; `Piece` asks every
  question in the world frame and hands states back in the template frame, so rotated pieces come out right.
- Not seen in a game yet (Ian runs the tests). Code-built pieces that don't use templates (vanilla mineshafts,
  strongholds, the old witch hut) are not covered: #1868.
- The temple traps' pistons, dispensers, observers and droppers were restored (Ian, 2026-12-02, #1870) after
  swapping them for unpowered Create parts stopped the traps. The replacements below are implemented, but their
  behavior in placed structures is not yet verified; keep #1878 open until each trap family fires in game.
- Since 2026-12-11 (#1878; Ian: "create new magical, electrical, or mechanical traps using other systems"), two of
  them have pack traps, swapped in by Exile Wilderness's `structure_rewrites/traps.json` with their facing, state and
  load kept: dispensers become **dart traps** (mechanical; shoot or pour what they hold on a pulse; a wrench disarms
  one) and observers **warding eyes** (magical; pulse when what they watch changes; Botania's or Ars Nouveau's wand
  dispels one). Neither drops itself when broken. The pattern for pistons, droppers and crafters is in
  `block/trap/Traps.java`. Both still wear the vanilla part's model until they are drawn (#3391).
- The rest followed the same day (#1878): pistons become **ram traps** and sticky pistons **hooked ram traps**
  (mechanical; shove out on a pulse, the hooked one pulls back; a wrench disarms one, out or in), droppers **spill
  traps** (mechanical; tip one of their load out or into what they face) and crafters **conjuring frames** (magical;
  conjure what their pattern makes; a wand dispels one). The spill trap and the frame keep vanilla's dropper and
  crafter block entities (`Traps.addBlockEntityBlocks`); a ram carries vanilla's piston head, which
  `mixin.TrapPistonHeadMixin` lets it hold. All the trap parts are off `DENY` but the piston head and moving piston;
  `traps.json` loads after the ledger's swaps, so its swaps win.
- This hook and the decor motifs' each keep a piece view and a wood lookup; one of each once #1864 lands: #1869.

Issue: #1866.

## Blocks above their place's act (#3115)

The rewrites above follow the ledger's cuts; they don't hold a kept block to the act of the place it stands in. Where
a template places a block of a later act as scenery, the template itself is overridden: `tools/structures/act_leaks.py`
reads it from the jar and writes it, changed only there, under `datapacks/exile-progression/data/NS/structure/`
(lossless, through `nbt_patch.py`; `--check` holds the overrides to the jars). So far: the single gold block (Act 2)
in Additional Structures' sphinx, `pyramid_2`, `desert_pillars_2` and three villager statues and in Trek's small desert
ruins becomes a honeycomb block (the same yellow, Act 0), and Create LTAB's cave rig (`cave_ruins/cave_ruin3`) has
andesite casing where its five mechanical drills (Act 1) stood. Add an entry to `LEAKS` for the next one.
