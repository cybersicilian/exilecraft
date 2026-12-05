# Vanilla work blocks out, every multiblock upgraded

Ian, 2026-12-05: "Let's ditch the furnace and other vanilla crafting blocks altogether — from world generation, etc.
... let's update the schematics to do it from multiblocks rather than individual blocks", and "implicit to all
multiblocks I want you to go ahead and allow them to be upgraded, sort of like oritech's system (actually, can we
extend oritech's system comprehensively throughout the modpack accordingly?)". His card answers are in
[design-calls-upgrades.md](../progression/design-calls-upgrades.md): move the verbs and cut all 14 blocks; per-act
grades; every multiblock, built on Oritech's own multiblock model; where a multiblock doesn't fit, rework the
structure.

Umbrella issue: {UMBRELLA}.

## 1. Upgrades: Oritech's model, pack-wide

Oritech has two ideas (its fork lives in `mods/oritech`):

- **Machine cores.** A machine's frame holds core blocks (`oritech:machine_core_1` to `_7`, quality 1 to 7). The
  machine's core quality is the **average** of its cores' (`MultiblockMachineEntity.coreQuality`).
- **Addons.** Upgrade blocks stand against fixed slots on the machine (`MachineAddonController`). The search runs
  `quality + 1` rings and counts at most `quality` extenders; each extender opens the blocks around it. Speed and
  efficiency sum as fractions and become reciprocals (`additiveAddons`); capacity, chambers and burst add.

The pack keeps both ideas and makes them shape-free:

| Piece | Where | What |
| --- | --- | --- |
| Rules | `libs/exile-rules/.../multiblock/upgrade/` (`UpgradeEffect`, `Upgrade`, `UpgradeStats`, `UpgradeSearch`; `UpgradeSearchTest`) | An upgrade's effect as additive fractions (speed, efficiency, capacity, chambers, yield, extender) and its act grade. Stats combine by Oritech's additive rule. The search takes any footprint: every cell touching it is a slot, the first `slots` upgrades count in a fixed order, and extenders follow Oritech's rule, each adding 2 slots. Core quality is the average of the cores in the footprint, or `quality(act)` (1 through Act 2, then +1 every three acts) for a machine with none |
| Table | `data/<ns>/exile/machine_upgrades/*.json`, `exile_core/multiblock/upgrade/UpgradeTable` | Which blocks are upgrades (kind, act, effect) and which are cores (quality). `exile_core/exile/machine_upgrades/oritech.json` makes Oritech's addons the Act 7 grade (ultimate Act 8) and its cores 1 to 7 |
| Reader | `exile_core/multiblock/upgrade/MachineUpgrades` | `read(level, footprint, slots, fallbackAct)` for any machine; `mark` lights Oritech's `addon_used` on upgrades that count |
| Patterns | `MultiblockDefinition` (`"upgrades": { "slots": 4, "act": 1 }`, optional; every structure takes upgrades), `MultiblockControllerBlockEntity.upgrades()`, `FormedMultiblock.upgrades()` | Read on every check beside the shape; the watcher's reach grows by 4 so a placed upgrade wakes the controller. The storehouse multiplies its per-cell density by capacity. The formed machines (#2298) get it through the controller |

Two choices differ from Oritech, because a pack machine has no fixed slot list. Its whole outside counts as slots,
so a budget (`slots`, default 4, +2 per extender) stands in for Oritech's handful of fixed positions. Oritech's own
machines keep their native addon search, so nothing counts twice.

### Grades

Ian chose per-act grades: each upgrade kind comes in a grade per act, Oritech's blocks being the Act 7 grade. Earlier
grades are pack blocks yet to be drawn ({GRADES}). This is a deliberate exception to rule 2 and to material roles,
for upgrades only. The pack's own core blocks per act, for the frames of Exile multiblocks, land in the same issue.

### Who reads upgrades

| System | Hook | Issue |
| --- | --- | --- |
| Exile patterns (storehouse, factory hall), formed machines | Done in the controller; the storehouse reads capacity | this change, #2298 |
| Built kiln, bloomery | `pottery/KilnHatchBlockEntity` (`KilnRules.ticks`, `need`, `capacity`), `smelting/BlastFurnaceBlockEntity` (`SMELT_TICKS`, `BURN_PER_TICK`, `BlastRules.capacity`); footprint = chamber walls, shaft and walls | {KILN} |
| Workshops, station ladders | `WorkshopTableBlockEntity` work seconds, `crafting/tier/StationTiers` `Standing` (stroke ticks, units per stroke); footprint = the station only (a room grows, so its slots would too) | {ROOMS} |
| Immersive Engineering's kept machines | Coke oven, blast furnaces: `FurnaceHandler` (`processSpeed`, burn time); excavator: `ExcavatorLogic`; sample drill: `SampleDrillBlockEntity`. Footprint from the multiblock's template and orientation | {IE} |
| Create, TFMG, Tinkers, Satiscraftory, CelesTech | Create boiler `BoilerData`; TFMG `getProcessingDuration` (blast furnace, coke oven, distillation); Tinkers `MeltingModule`/`FuelModule` (precedent: `AlloyCrucible.inShell`); Manifold `MachinePace`; CelesTech `EfectosMejora` (#1399). Create's single-block machines already have `MachineBoosts` | {OTHERS} |

Each adapter is thin: give the footprint, call `MachineUpgrades.read` when the machine forms or changes, cache the
result, multiply at the machine's own time, fuel, capacity and output points. A shared `MachineUpgradeHost` interface
in Exile Core's `api` comes with the first adapter, modelled on `boost/MachineBoosts.Adapter`.

## 2. The 14 vanilla work blocks

Already cut: crafting table, furnace, blast furnace, brewing stand, crafter. To cut now (Ian's card), each once its
replacement holds the job:

| Block | Its job today | Goes to | Blockers | Issue |
| --- | --- | --- | --- | --- |
| Smoker | Kitchen oven part; smoking recipes; Preserving (`NicheMakes`) | The kitchen's oven: Let's Do Smoker's smoking station (`smoker:smoking_station`) and the stoves | 4 smoking recipes' station rows (`food.csv`); butcher and cook work sites | {SMOKER} |
| Anvil (chipped, damaged) | Forging tier 1; Tinkers repair; renaming; Resonance costs | `exile_tinkers:steel_anvil` | No tier-1 anvil without it (iron and bronze forge on tier 1, Acts 1-3): a pack iron anvil or a steel anvil at tier 1; the steel anvil has no menu by design; AE2's name press swaps to the anvil | {ANVIL} |
| Smithing table | Toolsmith work site; "trims only" | Steel anvil per the card. Trims already moved to the assembly bench (`TrimPlans`), so only the work site moves | Toolsmith, smith and mechanic work sites | {ANVIL} |
| Stonecutter | Stonecutting recipes (58 station rows); Masonry | Chipped's mason table, the masonry station | Stonecutting needs a host block | {STONE} |
| Loom | The textile room's hub; banners; Tailoring | Chipped's loom table as the hub | `TextileRoom`, `LoomResultMixin`, shepherd work site | {LOOM} |
| Cartography table | Cartographer work site; decor | A survey desk (no block yet) | A block to stand for the desk | {CARTO} |
| Fletching table, grindstone | Arrows; salvage (`exile_tinkers/station/FletchingTable`, `Grindstone`) | Exile Tinkers' assembly benches | Sneak-use on a bench is the assembly's; joinery tier 2 needs a new part; fletcher, hunter, weaponsmith work sites | {FLETCH} |
| Enchanting table | Apothic Enchanting's screen; the Enchanting skill | `exile_core:arcana_bench`, opening Apothic's screen | The menu's still-valid check names the vanilla block; bookshelf power reads around the table | {ENCHANT} |

Townsfolk find work through vanilla points of interest: mason (stonecutter), toolsmith (smithing table), weaponsmith
(grindstone), fletcher (fletching table), cartographer (cartography table), butcher (smoker), shepherd (loom). Before
a block goes, its trade gets a site on the replacement (`exile_commons/world/WorkSitePois`, which already does this
for the armorer, tailor and cleric), with `exile/workplaces/defaults.json` listing both: {SITES}.

Each cut is a ledger row in `docs/progression/ledger/vanilla.csv` (copy the existing cut rows' wording), then
`tools/progression/build.py` (cuts.md), the hidden tag, and the loot scrub (`scrub_purposeless_loot.py`, through
regen). `RetiredStations` gets a `retired_*` tag for any block left in the world as decor.

## 3. Structures build multiblocks

Every template piece passes through `world/rewrite/StructureRewrites` (docs/structure-rewrites.md). A station rule
can now carry `stamps`: multiblocks written with the station's front to the south, its cell `[0, 0, 0]` where the
station stood (`world/rewrite/Stamp`). The stamp turns to whichever side disturbs the building least: open air costs
nothing, a void cell (terrain) little, a solid block more. So the building is reworked around the multiblock (Ian's
call) rather than the multiblock shrunk to one block. A stamp never takes a guarded block
(`#exile_core:structure_rewrites/guarded`: doors, beds, ladders, jigsaws, spawners; any block entity; any other
station), never leaves the piece's box, and fills the floor under ground cells that would stand on air. A rule tries
its stamps in order, then its single blocks.

{CENSUS}

Code-built pieces (the swamp hut and others) don't pass through templates: {CODEBUILT}.

## Order

1. Upgrades core (this change), then the grades ({GRADES}) so early machines have something to take.
2. Structure stamps for the stations that already have pack replacements (this change).
3. Work sites ({SITES}), then each cut in the table above.
4. Adapters: kiln and bloomery first (Act 1), then rooms, IE, the rest.
