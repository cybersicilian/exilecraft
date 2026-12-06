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
station stood. It turns to the side that disturbs the building least (air free, a void cell 1, a solid block 4),
never takes a guarded block (`#exile_core:structure_rewrites/guarded`, any block entity, any other station), never
leaves the piece's box, and fills the floor under ground cells that would stand on air.

| Placed by the structure | Stamp first | Then |
|---|---|---|
| `minecraft:crafting_table` | carpenter's corner: the stump and a sawhorse | the stump |
| a smithy's furnace, `minecraft:blast_furnace` | the bloomery: the hearth under a 3-high brick shaft, open on top | the hearth |
| any other furnace | a kitchen: the stove between a cook's table and a prep table | the stove |
| `minecraft:brewing_stand` | the apothecary: the Alchemy bench and a cauldron | the bench |
| `minecraft:smoker` | a kitchen around Let's Do Smoker's smoking station | the smoking station |
| anvils, `minecraft:smithing_table` | — | `exile_tinkers:steel_anvil` |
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

Left in [#2418](https://github.com/cybersicilian/exilecraft/issues/2418): stamps per room class (a row3 counter
merging a kitchen's run of furnaces and smokers, a smithy's hearth line merging its cluster), and hand reworks in a
data pack of the crowded templates the census names (smithies such as `incendium:castle/rooms/2x1/blacksmith`,
`neovitae:mini_dungeon/armoury`; one-of-everything rooms such as `trek:overworld/common/mushroom_house`; the TLC lost
castle's kitchens of 8 to 11 furnaces; `trek:overworld/rare/pillager_mansion`, `goety:dark_manor/dark_manor`). The
full report, definitions and tables: [structures/station-census.md](structures/station-census.md); the scripts in
`tools/structures/station_census/` rebuild it (`collect.py` then `stations_census.py`).

**Outside templates.** Code-built pieces (YUNG's mineshaft rooms, Twilight Forest's Dark Tower and Knight
Stronghold) place blocks one by one through `StructurePiece.placeBlock`, so `mixin/world/StructurePieceRewriteMixin`
passes each through `StructureRewrites.rewriteOne`: the swaps and the first plain station rule (no stamps, no `near`).
Artifacts' underground campsite is a feature: `datapacks/exile-world/data/artifacts/worldgen/configured_feature/
campsite.json` gives it stumps, Chipped tables, stone stoves and the clay cauldron. The pack's own builders
(capitals, landmarks, the Foundry, the Emporium) and Twilight's Lich Tower markers place blocks directly: [#2417](https://github.com/cybersicilian/exilecraft/issues/2417).
Vanilla's mineshafts and strongholds place no work block; its swamp hut does, but it is switched off.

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
- The temple traps' pistons, dispensers, observers and droppers stay as working traps (Ian, 2026-12-02, #1870).
  Swapped for the ledger's Create parts they sat still with no rotation and the traps stopped firing, so he had
  them restored. Traps built from pack parts, so these can go: #1878.
- This hook and the decor motifs' each keep a piece view and a wood lookup; one of each once #1864 lands: #1869.

Issue: #1866.
