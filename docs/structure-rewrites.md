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

## What the swaps leave alone

`gen_ledger_swaps.py` keeps a row out when:

- its replacement is not one registered block (a mechanism, a tag, several blocks, "see the specific rows");
- the block works where structures put it: spawners, trial spawners and vaults; jigsaws, structure blocks and voids,
  barriers, bedrock, light; infested stone; portals and a moving piston; locked and boss-door dungeon blocks;
  copycats, whose look is their block entity (`DENY`);
- the replacement would break it in place (`WRONG_IN_PLACE`, each with its reason): Supplementaries' sack and Twilight's
  keepsake casket hold loot; a cannon mount is not a cannon; Create's experience block would become a fluid; an
  imbuement chamber would become a working mana pool; a pulley would become a rope pulley needing rotation;
  Naturalist's knapsacks hold their contents; Twilight's uncrafting table would become a crushing wheel;
- a station rule places it by context instead (`CURATED`: crafting tables, furnaces, brewing stands).

The 2026-12-02 scan (10,676 templates from the client's 417 jars plus vanilla 1.21.1) found 68 of the 1,550 swaps in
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
  fill from the building (see `world/rewrite/Rule`); `near` and `radius` limit a rule to a setting.
  `state_aliases` carries a property the two blocks name differently (`"extended=true": ["state=extended"]`).
- **A replacement right for the item but wrong in place** (a piston head is not a whole piston): `IN_PLACE` in the
  generator. Any datapack can
  add a file under `exile/structure_rewrites/`.

## Notes

- Stations found in structures are found loot, as vanilla villages' smithing tables were (soft gates): a village
  kitchen may hand an Act 0 player a Farmer's Delight stove (Act 1), a smithy a blast furnace hearth (Act 1).
- Positions are the world's, states the template's until placement mirrors and rotates them; `Piece` asks every
  question in the world frame and hands states back in the template frame, so rotated pieces come out right.
- Not seen in a game yet (Ian runs the tests). Code-built pieces that don't use templates (vanilla mineshafts,
  strongholds, the old witch hut) are not covered: #1868.
- **Temple traps' redstone parts are replaced too** (Ian, 2026-12-02: "replace them", #1870): they become the ledger's
  Create parts. Sticky pistons and pistons become mechanical pistons (an extended one stays extended, its head Create's
  piston head), dispensers deployers, observers smart observers, droppers andesite funnels, crafters mechanical
  crafters. With no rotation under them they don't move, so the traps no longer fire; their tripwires and redstone
  stay. Traps that fire again with pack parts: #1878.
- This hook and the decor motifs' each keep a piece view and a wood lookup; one of each once #1864 lands: #1869.

Issue: #1866.
