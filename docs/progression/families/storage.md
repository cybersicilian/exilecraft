# Storage family

AE2, AE2 Wireless Terminals, MEGA Cells, ExtendedAE, Storage Drawers, Sophisticated Backpacks and Core, Curios and
Polymorph (Tom's Simple Storage and Contraption Terminals were cut on 2 Dec 2026, #73). Ledger: `docs/progression/ledger/storage.csv` (298 rows, every
item and block of the eight jars with content covered: 889 ids, 0 uncovered). Audited 29 Nov 2026.

## What was checked

Every item, block, recipe (1,134 across the jars), loot table and worldgen entry in the content index for these jars,
against design.md ("Storage", "Inventory", the redundancy audit and the 2026-11-28 audit), whats-in-the-pack.md (AE2
add-on verdicts), materials.md (certus, fluix, silicon, meteorites, Resonium) and issues #73, #76, #95, #96. Installed
configs were read for every key set. Curios and Polymorph register no items; they get mechanic rows.

## Act ladder

| Act | What opens | Gate |
| --- | --- | --- |
| 0 | Curios (3 accessory slots), Polymorph | start |
| 1 | Backpack (9 slots, worn on the back), upgrade base, pickup, filter, deposit, restock, refill, crafting (2x2), smelting, smoking, tank, pump, tool swapper; sky stone decor and the press cube (found) | Tuned Core, brass |
| 2 | Feeding upgrade | gold |
| 3 | Storage Drawers: drawers, compacting drawers, controller, keys, conversion, density tier I; backpack compacting and magnet | Resonium salts, bronze, lapis |
| 4 | Riveted backpack (18 slots); drawer and backpack void upgrades; illumination | steel, Keeper's Crucible, obsidian |
| 6 | Drawer density tier II (the Advanced backpack upgrades are cut, #1369) | echo shards, diamond |
| 7 | AE2: certus growth, charger, inscriber, controller, drives, 1k item cells, Resonium cell (4k, holds blocks), 1k fluid cells, buses, terminals, autocrafting; drawer tier III; Nether Star backpack (27 slots) | nickel, Nether Star, Liquid Resonance |
| 8 | Matter condenser, singularities; ExtendedAE (crystal assembler, circuit cutter, fixer, Assembler Matrix, faster buses and providers); MEGA bulk cell, compression, sky steel | platinum |
| 9 | Wireless (access points, terminals, universal terminal, ExtendedAE connectors), quantum rings and bridge card, spatial IO; space backpack (36 slots) | prometheum |

## What the data pack, configs and Core data change

Data pack (`datapacks/exile-progression/data/{ae2,extendedae,megacells,storagedrawers,sophisticatedbackpacks,sophisticatedcore,curios}`,
604 files): 101 recipes rewritten or added, 488 removed, 10 loot tables, 2 tags, 3 Curios slot files.

- **AE2 gates.** Inscriber and charger need steel and nickel; the controller needs a Nether Star; the condenser needs
  platinum; the quantum ring, spatial IO port and wireless receiver need prometheum.
- **Wireless terminals (Act 9).** Make a receiver with prometheum. Combine any two of the wireless crafting,
  pattern access and pattern encoding terminals into one Universal Terminal. Add the third to use all three modes.
  Carry a terminal for hand use. Wear one in the accessory pool for [automatic ammunition](../../ammo-and-turrets.md).
- **Certus grown in Liquid Resonance.** A new transform (`ae2:transform/budding_certus_from_nether_star`): a Nether Star,
  a quartz block and Resonium salts dropped in Liquid Resonance (`#c:experience`) give flawed budding certus. The budding
  steps and certus regrowth now need Liquid Resonance instead of water. Fluix stays charged certus, redstone and quartz in water.
- **Resonium cell.** The 4k component takes Resonium salts in place of redstone: the 4k cell is the Resonium cell, the
  one that will hold placeable blocks (hook). 16k to 256k cells, components and crafting storage are merged away.
- **Silicon.** AE2's certus-dust smelting is removed; ExtendedAE's quartz blend (quartz, carbon, sand) is the one recipe.
- **Drawers.** Every drawer recipe adds one Resonium salts; compacting drawers, controller, controller IO and the three
  density upgrades use Resonium salts, echo shards and certus with bronze, steel and nickel.
- **Backpacks.** Four tiers on the four inventory steps: backpack (Tuned Core, brass), iron (Keeper's Crucible, steel),
  diamond (Nether Star, nickel), netherite (prometheum, ender pearls; no smithing template). Compacting takes Resonium; the
  tool swapper loses its wooden tools. Chest loot inject tables emptied.
- **Loot.** AE2's Hero of the Village gift gives sky stone only (no Act 7 certus or fluix at Act 1).
- **Tags.** `#ae2:p2p_attunements/fe_p2p_tunnel` and `fluid_p2p_tunnel` emptied.
- **Curios.** `curio` slot size 3 and `back` size 1, assigned to players.

Configs: `pack/config/sophisticatedbackpacks-common.toml` (no chest loot), `pack/config/sophisticatedcore-common.toml`
(42 items switched off), `pack/config/sophisticatedbackpacks-server.toml` (slot counts 9/18/27/36, upgrade
slots 1/2/4/6, mobs never wear backpacks, one worn backpack, no XP mending), `pack/config/storagedrawers-common.v2.toml`
(four density tiers, creative, hopper, magnet, redstone and portability upgrades off), `pack/config/extendedae-common.toml`
(crystal assembler can't skip the presses). Every key exists in the installed defaults.

Core data: `furniture/storagedrawers.json` (drawers score as storage furniture, Act 3), `machine_xp/extendedae.json`,
`machine_xp/megacells.json`, `machine_xp/storagedrawers.json`; `machine_xp/ae2.json` loses the cut crank, vibration
chamber and spatial anchor.

## Cuts (full list in the ledger and cuts.md)

| Cut | Replaced by |
| --- | --- |
| AE2 crank, vibration chamber, crystal resonance generator | Energy acceptor on the Oritech FE network |
| AE2 FE and fluid P2P tunnels | Oritech cables; Create pipes |
| AE2 sky stone tank | Create fluid tank |
| AE2 spatial anchor | Outpost Deeds |
| AE2 certus, nether quartz and fluix tools, fluix template, charged staff, matter cannon | Tinkers |
| AE2 wrenches; nether quartz knife | Create wrench; certus knife |
| AE2 entropy manipulator | Create fans and the furnace |
| AE2 16k-256k cells, components, crafting storage; fluid 4k-256k | AE2 1k and 4k (Resonium) cells, 1k fluid cells, 1k crafting storage |
| ExtendedAE infinity cells, void cell | Finite wells and Create Cobblestone; the void card |
| ExtendedAE extended drive, extended molecular assembler | AE2 drive; Assembler Matrix |
| MEGA sized cells, MEGA crafting blocks, superdense cell, greater energy card | AE2 cells, bulk cell, AE2 crafting blocks, dense energy cell, energy card |
| MEGA interface and pattern provider | ExtendedAE's extended ones (one bigger provider) |
| Drawers: storage tiers IV-VII, creative, hopper, magnet, redstone, portability | Tiers I-III; Create funnels; Create threshold switch |
| Backpacks: copper and gold tiers | Iron and diamond tiers |
| Backpack stack upgrades, inception, everlasting, infinity | Backpack tiers; gravestones |
| Backpack blasting, alchemy, anvil, smithing, stonecutter, Chipped, battery, XP pump, mob catcher | Smelting upgrade, flasks, forge, masonry table, Chipped benches, Oritech storage, skill XP, leads |
| Sophisticated Core ender linker, XP bucket | AE2 wireless (Act 9); Liquid Resonance |

## Hooks needed (each ready to become an issue)

Status 2026-12-11: 1-8, 10 and 11 are built (#950, #951, #953, #96, #2490, #2575, `P2PAttunementMixin`, the replaced
`acquirable_job_site` tag); 9 (the accessory pool's growth from 3 to 6) belongs to [accessories.md](../../accessories.md).
What is left is compiling and seeing them, tracked in [systems/storage.md](../../systems/storage.md).

1. **AE2: only the Resonium cell holds placeable blocks**
   - What: AE2 cells other than `ae2:item_storage_cell_4k` and `ae2:portable_item_cell_4k` refuse placeable `BlockItem`s.
     The annihilation plane sends blocks only to a Resonium cell or to a storage bus on a stockpile.
   - Why: the stockpile rule (design "Storage", #76). Blocks always take space somewhere, with Resonium cells from Act 7.
   - Where: an AE2 storage-cell filter mixin in Exile Core `compat`.
   - Done when: in a dev world a 1k cell refuses cobblestone and a 4k cell takes it.
   - Built (#950): `compat/ae2/Ae2Cells` with `BasicCellRefusesBlocksMixin`; the Resonium cells are the item tag
     `#exile_core:storage/holds_blocks`; `Ae2BeamGameTest.onlyTheResoniumCellHoldsBlocks` (with `-PwithAe2`). The
     annihilation plane needs nothing more: everything it breaks goes through the same cell insert (#2647).
2. **Drawers count as stockpiles; chests refuse blocks**
   - What: Core's `StockpileAccess` reads a drawer controller as one stockpile. Chests, vaults and placed backpacks refuse blocks.
   - Why: drawers are the Act 3 stockpile (#76); craft-from-nearby and town storehouses must see them.
   - Where: Exile Core stockpile code, plus a Storage Drawers compat class.
   - Done when: craft-from-nearby takes from a drawer, and a chest refuses a block.
3. **The backpack is the inventory growth**
   - What: Start with 18 personal slots including the hotbar. Packrat, Pouches and Expedition Kit can open two more nine-slot rows in total. A backpack's upgrades work only from the Curios back slot.
   - Why: design "Inventory" and #95 and #16. Backpacks add 9/18/27/36 independently. That gives 27/36/45/54 at base capacity and 45/54/63/72 with both extra rows.
   - Where: an Exile Core inventory mixin; Sophisticated Backpacks compat.
   - Done when: a new player has 18 slots, and a worn leather backpack makes 27.
4. **Crafting grids sized by CraftGrid**
   - What: the backpack crafting upgrade (2x2, upgradable to 4x4), the AE2 crafting terminal and the ExtendedAE pattern
     terminals show the grid the player owns.
   - Why: one rule for grid size (#20, #96).
   - Where: `libs/exile-rules` `CraftGrid`; Exile Core compat for Sophisticated Backpacks and AE2.
   - Done when: each shows the player's owned grid, with a rules test.
5. **Backpack feeding and smelting follow the food and fuel rules**
   - What: the feeding upgrade picks varied meals and respects calories. The smelting and smoking upgrades burn by the
     fuel table (MJ) and the heat ladder.
   - Why: #95, #21, #35, #52.
   - Where: Exile Core compat for Sophisticated Backpacks.
   - Done when: the feeding upgrade rotates dishes, and a backpack furnace can't smelt iron on wood.
6. **Contraption storage on our storage** (done 2 Dec 2026, #73)
   - What: a Create contraption's chests and vaults count as nearby storage wherever it stands, moving or parked, so
     the nearby panel, craft from nearby, porters and towns reach them. Items-only mounts keep the chest rule.
   - Why: Contraption Terminals only made Tom's Simple Storage terminals work on contraptions, a second storage network
     (#49). Both mods are cut; nothing of Tom's can be crafted or found.
   - Where: Exile Core `compat/ContraptionStores` (a `PackAnimals.addSource` moving-storage source).
   - Docked, AE2 reaches a contraption through Create's portable storage interface and an ME storage bus.
7. **Starfall craters replace AE2 meteorites** (landed 6 Dec 2026 uncompiled, #2490 M16; Ian: "combine them both to
   serve the same role")
   - What: one meteorite. The Starfall crater (`exile_frontier:starfall_crater`) is AE2's meteorite structure type under
     our placement, so it keeps sky stone and the mysterious cube with the inscriber presses; its core is drawn from
     `#exile_frontier:starfall_core` (Starglass and the fallen materials once #948 registers them; sky stone until then),
     with no budding certus and no quartz buds. `#ae2:has_meteorites` is emptied, so AE2's own meteorite never places.
   - Why: one crater structure feeds both AE2's presses and Starglass (#948, #1122). AE2's meteorites gave early budding
     certus, inert before Act 7.
   - Where: Exile Core `mixin/compat/ae2/StarfallCoreMixin`; Exile Frontier `worldgen/structure{,_set}/starfall_crater.json`,
     `tags/worldgen/biome/has_starfall_craters.json`, `tags/block/starfall_core.json` and
     `data/ae2/tags/worldgen/biome/has_meteorites.json`. AE2's meteorite compass still points at craters (it tracks sky
     stone, not the structure).
   - Open: craters stand from world generation, not after the Tolling Ring falls (#2534).
   - Done when: no AE2 meteorite generates, and presses and Starglass come from craters.
8. **AE2 P2P: no FE or fluid attunement**
   - What: stop FE and fluid P2P tunnels being attuned by any item with an energy or fluid capability. The tags are
     already emptied.
   - Why: power moves on Oritech cables and fluids in Create pipes.
   - Where: a mixin on AE2's P2P attunement in Exile Core.
   - Done when: a bucket or a battery no longer turns an ME P2P into a fluid or FE tunnel.
9. **Curios accessory slots grow from 3 to 6**
   - What: modifiers on the `curio` slot from the Keeper's Crucible, the Ender Dragon and a CelesTech implant.
   - Why: the accessory plan (whats-in-the-pack).
   - Where: Exile Frontier, through the Curios API. The data pack sets the base of 3 and 1 back slot.
   - Done when: each milestone adds one slot.
10. **One pattern system for all autocrafters**
    - What: AE2 molecular assemblers, the ExtendedAE Assembler Matrix, Create mechanical crafters and Oritech assemblers
      share patterns and research.
    - Why: the audit row "Automation".
    - Where: Exile Core, with AE2 and Oritech compat.
    - Done when: one encoded pattern drives all of them.
11. **AE2 fluix researcher villager removed**
    - What: AE2's villager profession sells Act 7 certus and fluix for emeralds.
    - Why: no emerald trades (rule 8), and nothing out of act.
    - Where: drop `ae2:fluix_researcher` from `#minecraft:acquirable_job_site` (vanilla family), or a rule in Exile Commons.
    - Done when: no villager takes the profession.

## Wave 2

- **Holes:** `check_holes.py --family storage` went from 81 to 5.
  - One empty tag was mine: `#c:storage_blocks/quartz` doesn't exist, so the recipe now uses `minecraft:quartz_block`.
  - 75 were `#c:dusts/resonium`. Ruling R9 filled them: materials tagged `exile_core:resonium_salts` plus
    `minecraft:amethyst_shard` as the stand-in. Every drawer, the AE2 4k component and the backpack compacting
    upgrade can now be crafted. Until Core registers the salts, the stand-in puts drawers at amethyst (geodes, Act 2).
  - The 5 left are `#c:experience` in AE2's transform `circumstance`. That is a fluid tag, not an item ingredient, so
    the checker reads it as an empty item tag. It is filled: under R10, magic's
    `data/c/tags/fluid/experience.json` holds CEI's experience fluid (Liquid Resonance).
- **R3:** the controller keeps the Nether Star. The bosses request for a Witherite controller is declined by that ruling.
- **Requests to storage, all checked:**
  - create-core (vaults at Act 3, logistics at Act 4), create-power (Stats & Power's locker cut) and decor (Create Deco
    and D&D containers as vault skins at Act 3; FramedBlocks' framed chest and secret storage hold non-placeables like
    chests): these agree with the ladder and need no change here.
  - materials: Resonium is `exile_core:resonium_salts` (R9). Silicon stays ExtendedAE's quartz blend, with AE2's
    certus-dust smelting removed.
  - magic: GuideME's item is hidden. AE2's guide item is hidden here, but it stays readable by GuideME's hold-key on
    items. I leave the key working; the Ledger replaces the guide.
  - gear declined a certus or fluix Tinkers material.
  - XP bottle: MEGA's experience cells are hidden, and the backpack XP pump is cut.
  - quark's Act 0 crate idea is theirs to place.
- **Generator** saved at `tools/progression/generators/storage/gen.py`. It is idempotent and writes the ledger, the data
  pack and the Core data. Configs are hand-written.

## Requests to other families

- **materials:** the tags these recipes use must exist: `#c:dusts/resonium` (Resonium salts, Act 3; rename here if
  you pick another form), `#c:ingots/nickel` (Act 7), `#c:ingots/platinum` (Act 8), `#c:ingots/prometheum` (Act 9),
  `#c:ingots/steel`, `#c:ingots/bronze`, `#c:ingots/brass`, `#c:plates/brass`. Sky steel is MEGA's own
  alloy at Act 8 and needs a Materials tab row. If your one silicon recipe isn't quartz plus carbon, remove
  `extendedae:smelting/quartz_blend` and `blasting/quartz_blend` too.
- **magic:** Liquid Resonance must be tagged `#c:experience` and placeable as a source block (AE2 checks the fluid in
  the world for its transforms).
- **create-core:** check Create's own AE2 compat recipes in the `create` namespace (crushing or mixing certus, fluix,
  sky stone) against Act 7 so they don't open certus early.
- **vanilla:** keep pistons craftable (AE2 buses and the inscriber use them); drop `ae2:fluix_researcher` from
  `#minecraft:acquirable_job_site`.
- **decor:** Every Compat should make drawers and trims for every pack wood (logical completion); they inherit the
  Resonium recipe shape only if Every Compat copies the oak recipe, so check.
- **gear:** AE2's tool and weapon cuts may want a Tinkers material for certus or fluix (a crystal head?), your call.
- **Frontier and the gear family:** other mods' per-type Curios slots (ring, necklace, spellbook, charm) still exist;
  see design call 4.

## Design calls

1. **AE2 and MEGA cell tiers.** Options: keep every byte tier; or one cell per verb. Recommendation and default: one per
   verb. 1k item cell (networked items), 4k Resonium cell (also holds blocks), 1k fluid cell, MEGA bulk cell (one type,
   no limit, compression). 16k-256k and every MEGA sized cell merge; crafting CPUs grow by building more 1k blocks.
2. **Storage Drawers density tiers.** Options: keep seven multiplier tiers, cut all, or keep a few tied to Resonium
   products (Ian's #76 wording). Default: three (I Resonium salts at Act 3, II echo at Act 6, III certus at Act 7).
   Density earns its place because floor space is the cost of storing blocks.
3. **Backpack tiers and size.** Options: six vanilla tiers with Sophisticated's large slot counts; or four tiers on the
   design's inventory steps. Default: four (Act 1, 4, 7, 9) with 9/18/27/36 slots and 1/2/4/6 upgrade slots, so the
   player's 18 plus the backpack hits the design's 27/36/45/54. Stack upgrades cut as numbers only.
4. **One accessory pool.** Options: Curios' per-type slots from each mod (ring, necklace, spellbook...), or one generic
   pool of 3 growing to 6 plus the back slot. Default applied: the generic pool and back slot are set; other mods' slot
   types are untouched until gear, magic and Frontier retag their curios into `#curios:curio`.
5. **ExtendedAE's bigger machines.** Options: cut them as stat tiers, or keep them as the Hardmode faster tier (the
   audit allows a second machine that runs the same recipe faster). Default: keep at Act 8, except the extended drive
   (density beats floor space) and the extended assembler (the Assembler Matrix is the one faster assembler).
6. **Portable stations in backpacks** (anvil, smithing, stonecutter, Chipped benches). Default: cut, so work happens at
   physical stations; only the crafting upgrade stays, sized by `CraftGrid` (#96).

## Unfinished or unverified

- #76: Recipe gates were restored in the committed data after later rewrites replaced them. The `c:dusts/resonium` tag still includes amethyst as the #1528 stand-in, and drawer trims, Core integration, AE2 cell filtering, drawer styling and in-world verification remain open. The storage generator and later recipe rewrite pipeline disagree; preserve these gates when regenerating.

- No game launch: the AE2 transform `circumstance` fluid form, the Curios slot and entity file shape and the
  Sophisticated `backpack_upgrade` type for the netherite tier are written from the mods' formats, not tested in game.
- Recipes that need tags nobody fills yet (`#c:dusts/resonium`, `#c:ingots/prometheum`) are uncraftable until the
  materials family adds them; that is the gate, not a hole, since nothing earlier depends on them.

## Wave 3: consolidation

I judged every line of `consolidate/storage.md`, then looked past it. The results are 6 merges and 2 cuts (sky bronze
counts its ingot and block), with no folds. Six recipes were retargeted. `machine_xp/megacells.json` is gone, because
nothing in it is left.

**Merged or cut**
- `ae2:ender_dust` merges into `garnished:crushed_ender_pearl`. Both are `#c:dusts/ender_pearl`, and the Create
  millstone makes Garnished's. AE2's inscriber recipe is disabled, and every AE2 recipe uses the tag.
- `ae2:dense_energy_cell` merges into `ae2:energy_cell`. A bigger battery is numbers only. The energy card, both AE2
  wireless terminals, the two ae2wtlib pattern terminals and ExtendedAE's wireless pattern terminal now take an energy cell.
- `megacells:cell_dock` merges into `ae2:drive`: one block holds cells on the network.
- `megacells:portable_cell_workbench` merges into `ae2:cell_workbench`, and `megacells:mega_item_cell_housing` into
  `ae2:item_cell_housing` (the workbench was its last use).
- `ae2:smooth_sky_stone_chest` merges into `ae2:sky_stone_chest`: one sky stone chest.
- `ae2:name_press` is cut, replaced by the anvil: renaming is the anvil's job.
- `megacells:sky_bronze_ingot` and `sky_bronze_block` are cut. They were a dead end once the MEGA fluid cells merged.

**Kept: different job**
- Silicon (`ae2:silicon` against `chemlib:silicon`). Materials made AE2's the `#c:silicon` survivor, and ChemLib's is
  the Chemist's Chart element. Merging two of materials' items is their call (request below).
- Void upgrades. The drawer's voids overflow in a block, and the backpack's voids what you pick up.
- Chains, all kept:
  - The energy acceptor and the toggle buses are block and part forms of one thing.
  - The pattern encoding terminal and the wireless booster are products in their own right.
  - The entro seed grows in water, which is an in-world verb.
  - The bulk component swaps between housings, as every AE2 component does. It can't fold, because its inputs and
    the cell's don't fit one 3x3 grid.
  - The compression card is an upgrade card.
  - The remote upgrade works by itself.
- Also checked:
  - ExtendedAE's crystal assembler transforms take the same inputs as AE2's in-world transforms at the same ratio, so
    it is a faster machine (allowed). The same holds for the circuit cutter against the inscriber.
  - Entro is ExtendedAE's own Act 8 crystal line.
  - Illuminated panels, cable looks, key buttons (in-world switches) and half or full drawers are looks and shapes.

**Requests**
- **create-core:** disable `create:milling/compat/ae2/ender_pearl`. It mills the merged AE2 ender dust, so the same
  millstone job is done twice.
- **late-tech:** `oritech:centrifuge/compat/ae2/endericcompound` uses `ae2:ender_dust`. Retarget it to
  `#c:dusts/ender_pearl`.
- **materials:** decide `chemlib:silicon` against `ae2:silicon`: one item per element, or a note that the chart element
  and the processor silicon are different jobs.

**Checks:** `build.py --check --coverage storage` is clean, and `check_datapacks.py` is OK. `check_holes.py` lists 5
lines, all the `#c:experience` fluid-tag false positive from wave 2.
