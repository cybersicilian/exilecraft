# Processing ladders and the craft tools

Ian, 2026-12-05: "resource processing should be increasingly skeumorphized - saws -> crank powered sawmills ->
sawmill factories for example for increased throughput. Thus, we should implement the GregTech tool suite", and
"Parts bin for gregtech pieces?"

This doc sets out, for each raw resource, a ladder of ways to process it. Each rung is more physical and handles more
than the one before, and each changes **how the work is set up**, not only how fast it goes. It also covers the hand
tools that work those rungs (the GregTech-style tool suite) and the parts pouch. The calls are in
[design-calls-processing.md](design-calls-processing.md). The station ladders in
[docs/crafting-stations.md](../crafting-stations.md) are the other half: they tier the artisan stations (joinery,
kitchen, smithy, textile, lab). These ladders tier the raw processing that feeds those stations.

## The rule

1. **Four kinds of rung, in order:** by hand with a tool, by crank, on rotation (Create), then a factory. The factory
   rung is both, by act (Ian's card, [#2365](https://github.com/cybersicilian/exilecraft/issues/2365)): at Acts 1-2 it is Create's machine on a belt; from Act 4 it is a formed
   factory on electricity, or on a beam from Act 7. This follows the power ladder (README § Acts: rotation, then
   electricity, then laser).
2. **Each rung changes the setup or the verb:**
   - Hand: you hold the tool and stroke one piece, and the tool wears.
   - Crank: you load a batch and turn a crank. No tool wears. By-products start here, and a townsperson or a Create
     deployer can turn the crank for you.
   - Rotation: belt-fed and unattended.
   - Factory: a formed building (Exile Core's form step, struck with any hammer, #2298) that adds a step
     the rungs below lack, such as grading, offcuts into parts or sorting by species. It never adds only throughput,
     and while unformed it works as the rung below.

   A rung that only adds speed or yield is cut (rule 2). The extra yield a rung gives comes with its new setup and is
   never its whole reason.
3. **A rung's yield is measured against the hand recipe** (`libs/exile-rules` `rules/work/Rung`). If the grid recipe
   changes, every rung moves with it.
4. **Upgrade in place, one rung to the next** ([design-calls-power-tiers.md](design-calls-power-tiers.md)):
   - The crank rung takes Create's logistics from the start (an item handler, a deployer on the crank).
   - The rotation rung keeps those belts and funnels.
   - The factory re-powers the line, or replaces one machine in it.
5. **One mod per job (rule 1).** A rung that a pack mod already does well is that mod's: Create's saw, press, millstone
   and crushing wheels, and Create Crafts & Additions' rolling mill. We build only the rungs below them (hand and
   crank) and the factories above them.
6. **Create's belt carries every item** between rungs ([#2369](https://github.com/cybersicilian/exilecraft/issues/2369)). Ladders feed and drain on Create belts only, and
   Satiscraftory's Mk1-3 are upgrades fitted to those belts at Acts 7-9.
6. **Soft gates (rule 12).** Every rung is reachable at its act. The lower rungs stay usable for ever, and the grid
   recipe always stays as the no-tool fallback.

## The craft tools (the GregTech suite, reimplemented)

GregTech is not ported. The reasons are the call of 2026-11-29 (DESIGN-CALLS: "I don't just want to add
gregtech for the sake of gregtech; I'd like it to weave"):

- GregTech CEu's materials, EU, voltage tiers and machine line break rules 1, 2 and 11 and the pack's one unit system.
- There is no 1.21.1 build to port from. A port would bring the whole material system with it.

Only the idea of the tool suite is taken: **a crafting tool is a verb**, used on a work surface and worn by the work.

- **Every tool is a Tinkers tool, in every material** (rule 6; Ian: "like tinkers where there are multiple
  materials, of course"): parts, materials, modifiers, repair and grade. The parts are the ones
  Tinkers already casts, so each tool is a new tool definition, not a new part.
- **Each verb is an item tag**, `#exile_core:tools/<verb>` (`saws` is built). Any item with the verb joins by tag, so
  a mod's own tool or a prefab can stand in. Code checks the tag and never an item.
- **Wear:**
  - On a work surface, a tool wears by one for each finished piece (`Worker.use`: Tinkers' own damage for a Tinkers
    tool).
  - In a grid recipe, a tool comes back worn by one instead of used up: recipe type `exile_core:tool_shapeless`
    (`crafting/ToolShapelessRecipe`, [#2334](https://github.com/cybersicilian/exilecraft/issues/2334)) hands back every ingredient in `#exile_core:tools`
    (the verb tags join it; shears too) through the item's own damage, so a Tinkers tool breaks to a broken tool. It
    works in the hand grid, at a stump or bench, in Create crafters and in AE2. Saw a plank for
    sticks or a stick for wooden pegs. File stock, cut wire, seat a gear or tighten screws with the
    corresponding tool. The crank sawmill still takes a saw as its permanent blade.

| Tool | Call | Verb | Item | Act | Where it works |
| --- | --- | --- | --- | --- | --- |
| **Saw** | **Built** | Rip a log into boards | `exile_tinkers:saw` (small blade + tool handle) | 0 | The sawhorse; it is the crank sawmill's blade |
| Knife | Exists | Cut soft things: open the stump, whittle, cut food and hide | `#exile_tinkers:carving_knives` (knapped blade, Tinkers dagger) | 0 | Stump, carving, cutting board |
| Hammer | Exists | Beat a workpiece; spall ore; strike a frame to form it | hammerstones and Tinkers hammers; every hammer is in `#exile_core:forming_hammers` | 0 | Forge anvil; the ore and metal ladders' hand rung; forming multiblocks |
| Mortar | Exists | Grind | `exile_core:mortar_and_pestle` (`#exile_core:kitchen_tools/mortar`) | 0 | Prep table handwork, alchemy |
| Wrench | Exists | Turn, set and take down machines | Create's wrench (`compat/MachineWrench`) | 1 | Every machine |
| **File** | **Built** ([#2333](https://github.com/cybersicilian/exilecraft/issues/2333)) | File an ingot into a rod or thread a rod into screws | `exile_tinkers:file` (small blade + tool binding + tool handle), `#exile_core:tools/files` | 0 | Hand grid and Bench Vise |
| **Wire cutters** | **Built** ([#2333](https://github.com/cybersicilian/exilecraft/issues/2333)), surface [#2690](https://github.com/cybersicilian/exilecraft/issues/2690) | Snip wire from a sheet or retrieve it from a wire tile | `exile_tinkers:wire_cutters` (small blade + tool binding + tool handle), `#exile_core:tools/wire_cutters` | 0 | Hand grid and wiring |
| **Chisel** | **Built**, Ian's card ([#2333](https://github.com/cybersicilian/exilecraft/issues/2333)) | Dress stone: rough block to ashlar, brick or carved face | `exile_tinkers:chisel` (small blade + tool binding + tool handle), `#exile_core:tools/chisels` | 0 | The stone ladder's mason table (#2335) |
| **Screwdriver** | **Built**, Ian's card ([#2333](https://github.com/cybersicilian/exilecraft/issues/2333)), surface [#2690](https://github.com/cybersicilian/exilecraft/issues/2690) | Fit screwed joints or remove drive upgrades | `exile_tinkers:screwdriver` (small blade + tool binding + tool handle), `#exile_core:tools/screwdrivers` | 0 | Chutes, brackets and machine upgrade plates |
| **Soft mallet** | **Built**, Ian's card ([#2333](https://github.com/cybersicilian/exilecraft/issues/2333)), surface [#2690](https://github.com/cybersicilian/exilecraft/issues/2690) | Seat a gear hub or true a fitted head | `exile_tinkers:soft_mallet` (hammer head + tool handle), `#exile_core:tools/soft_mallets` | 0 | Metal gears and the assembly bench |
| Crowbar, plunger, scoop | Cut | GregTech's cover removal, fluid unclogging, bee catching | none | - | The wrench, pipes, and the bug net already cover these |

The sprites follow [docs/sprite-style.md](../sprite-style.md): `tools/textures/tinkers_tool_drafts/craft_raw.png`
(ChatGPT, prompt beside it) draws the saw, file, wire cutters and screwdriver as one set; `tinkers_tool_drafts.py`
fits all four (`craft` sheet). The chisel and the soft mallet are not in that draft: until their own draft is drawn the
chisel wears the screwdriver's sprites and the mallet the mace's.

## The ladders

Act, power and the rung's verb. **Built** marks code in the tree. Each open rung has an issue (§ Tracking).

### Wood (built through the rotation rung)

| Rung | Act | Power | Setup | Verb | One log gives | State |
| --- | --- | --- | --- | --- | --- | --- |
| Grid | 0 | Hand | A log in your own grid or on the stump | Split | Its planks recipe (four in vanilla) | Vanilla |
| **Sawhorse** | 0 | Hand, saw | Lay a log across the horse; a stroke of the saw a use, five a log; the saw wears by one | Saw | 6 planks | **Built** |
| **Crank sawmill** | 0 | Crank (hand, townsperson, Create deployer) | Load up to a stack on the carriage; four turns of the crank a log; take the tray, or let a funnel empty it | Crank | 6 planks + 1 sawdust | **Built** |
| Mechanical saw | 1 | Rotation | Over a belt, unattended; fells trees on a contraption | Feed | Create's cutting recipes | Create |
| **Lumber mill** | 4 | Electricity | A formed factory: log deck, gang saw, sorting tables, a power block on any FE wire. One log is debarked and comes out as every product of its cutting plan in one pass (planks, slabs, sticks or Hearth & Timber beams, with sawdust and bark); the grader sends offcuts down to sticks; stacked on the tables by species | Plan the cut | 6 planks' worth, shared by the plan, + 1 sawdust + 1 bark strip | **Built** ([#2332](https://github.com/cybersicilian/exilecraft/issues/2332)); beams, bark and offcut grading added, not yet compiled ([#2682](https://github.com/cybersicilian/exilecraft/issues/2682), call 21); 400 FE a log checked against Act 4 power |

No laser rung: a beam that fells trees is the laser arm's separate road ([design-calls-power-tiers.md](design-calls-power-tiers.md)).

The parts of each built rung:

- **Sawhorse** (`exile_core:sawhorse`): three planks and four sticks, at the stump.
  - Code: `exile_core` `lumber/SawhorseBlock`. The log is a `Worktop` item and its stroke count is the worktop's work
    counter, so the block needs no block entity.
  - Each log costs 3 calories and gives 2 Logging XP.
  - A townsperson saws through `SawhorseBlock.WORK` (docs/station-work.md).
- **Crank sawmill** (`exile_core:crank_sawmill`): two logs, a saw (it becomes the blade), two cordage, a stick and
  three planks.
  - It has three parts, pointed at and never chosen by sneaking (Ian, 2026-12-02): the **crank** turns, the **tray**
    hands out, and the carriage takes logs.
  - Its item handler takes only logs that saw onto the carriage, and gives only from the tray, so Create's funnels and
    chutes feed and empty it.
  - A log is sawn only when the tray holds everything it gives, so nothing spills.
  - Each log costs 2 calories and gives 1.5 Logging XP. A deployer's fake player never tires and earns nothing.
- **Yields** come from the log's own planks recipe (`lumber/Sawing.handPlanks`), so every wood with a planks recipe
  saws, modded woods included (rule 3). The rungs are `Lumber.SAWHORSE` and `Lumber.CRANK_SAWMILL`.
  - Sawdust is `#c:dusts/wood`, Create Diesel Generators' wood chip: fuel from the one fuel table.
- **Tests:** `lumber/LumberGameTest` (a log saws into six planks and the saw wears by one; two logs fed through the
  handler come out as twelve planks) and `LumberTest` (the yields).

- **Lumber mill** (`exile/multiblocks/lumber_factory.json`, #2332): two sawhorses as the log deck, a stonecutter or
  Create saw as the gang saw (the controller), two sorting tables (crafting tables or barrels), a copper block behind
  the saw as the power part, on a timber frame; struck with any hammer.
  - Code: `exile_core` `lumber/LumberMill`, with `Milling` (the cut), `MillPanel` (Plan: boards, slabs, sticks,
    mixed) and `MillItems` (funnels on the deck and the tables).
  - It runs on the general `multiblock/form/FormedEnergyFaces` (FE faces on formed cells) and
    `multiblock/form/FormedStock`.
  - A cut of up to four logs every five seconds (upgrades: speed, jobs, capacity, draw); each log costs 400 FE.
  - The plan shares the log's plank-worth (`rules/work/CutPlan`). Slabs and sticks are converted at the pack's own
    recipe rate for that plank.
  - Tests: `lumber/LumberMillGameTest` and `CutPlanTest`.

### Stone

| Rung | Act | Power | Setup | Verb | State |
| --- | --- | --- | --- | --- | --- |
| Knapping | 0 | Hand | Flint and stone knapped into blades and heads | Knap | Built (act0) |
| Mason table | 0 | Hand, chisel | A stone block laid on the mason table (Chipped's, `#exile_core:mason_tables`); chisel strokes dress it into the chosen face: ashlar, brick, or carved. No banker block: the table the pack already has takes the chisel (#2490 M17). Rubble (cobblestone) dresses too, which the cutting menu can't do | Dress | Built, not yet compiled ([#2335](https://github.com/cybersicilian/exilecraft/issues/2335)); the chisel itself is [#2333](https://github.com/cybersicilian/exilecraft/issues/2333) |
| Crank stone saw | 1 | Crank | A frame saw fed sand and water; a stack of blocks cut into slabs (two a block) or tiles, by its fence; a sand lasts eight blocks, a water bucket sixteen; a gravel of offcuts every eighth block | Crank | Built, not yet compiled ([#2335](https://github.com/cybersicilian/exilecraft/issues/2335)) |
| Mechanical saw, crushing wheels | 1 | Rotation | Create's saw runs the stonecutting recipes; the wheels make gravel, sand and dust | Feed | Create |
| Quarry and stone mill | 4 | Electricity | A building that cuts blocks out of a face and dresses them to a plan | Plan the cut | [#2335](https://github.com/cybersicilian/exilecraft/issues/2335), with the multiblock call |

- **Where:** `stoneworks/MasonTable` (the top of every `#exile_core:mason_tables` block: lay, chisel, turn the face,
  lift off; `Workable` for townsfolk), `stoneworks/CrankStoneSawBlock` and its block entity, `StoneRegistry`; the cut
  itself is `StoneDressing`'s, shared with the Act 4 stoneworks yard (the stonecutting recipes and the yard's rubble
  map), so a new palette joins every rung at once. Rungs and feed in `exile.rules.work.Stone`.
- **Chisels:** `#exile_core:tools/chisels`, empty until the Tinkers chisel (#2333) joins it.
- **Water and tells (#2681):** pipes fill the saw's trough (4 buckets; water is kept in parts, so a piped bucket is
  sixteen cuts as a poured one is). The mason table reads its dressing dial at rest through a tell registered by its
  tag (`Tells.source(tag, …)`, for blocks other mods own). The client claims any block the stonecutter cuts when it
  is used on the table's top, so a laid block never shows as a ghost; the server places one it won't lay.
- **Masonry:** both rungs train it through the stonecutter's niche act (`cut_stone`), as the cutting menu does.
- **Tests:** `stoneworks/StoneLadderGameTest` (cobblestone dresses to stone bricks in six strokes and the chisel wears;
  the face turns to carved and the strokes start over; the saw cuts eight stone into sixteen slabs and a gravel with
  sand and water, and a tile once its fence is set) and `StoneTest` (the rungs and feed).

### Ore (dressing only; smelting is the materials session's)

This table is the one ore ladder (#2490 M10): every rung that dresses ore or changes its yield is a row here, and
an issue that adds a yield rung edits this table. Rungs differ by setup or verb, never by number alone: the gas-wash
plant is one machine whose Act 7 grade swaps oxygen for acid, and the Moon's dissolving plant makes new metals, not
more of the old.

| Rung | Act | Power | Setup | Verb | State |
| --- | --- | --- | --- | --- | --- |
| **Spalling** | 0 | Hand, hammer | Raw ore on a stone anvil, struck into crushed ore and gangue | Spall | **Built** ([#2336](https://github.com/cybersicilian/exilecraft/issues/2336)) |
| **Arrastra** | 0 | Hand | A clear 3×3 stone bed, Spalling Stone centre and wooden fence pivot. Push from four sides clockwise for up to four crushed ore and matching gravel. | Grind | #3861 |
| **Sifter** | 0 | Hand or frame drive | Strike the mesh with a loose stone on the six-block frame. One tailings block yields one sand every 40 ticks. | Screen | #3861 |
| Sifter Mesh | 0 | Hand | Crouch in water, crushed ore off hand, 2 calories and 40 ticks between uses. Keep six nuggets. | Pan | #3861 |
| **Rocker Box** | 0 | Hand | Six rocks beside water, three beside a current, nine nuggets per piece. Opposite logs and flow on an open side hold up to four pieces. | Wash | **Built** ([#2336](https://github.com/cybersicilian/exilecraft/issues/2336)) |
| **Crank stamp mill** | 1 | Crank | Stamps lifted by a cam; a stack of raw ore crushed, with gravel | Crank | **Built** ([#2336](https://github.com/cybersicilian/exilecraft/issues/2336)) |
| Crushing wheels, fan washing | 1-3 | Rotation | Create's own | Feed | Create |
| Gas-wash plant | 6 (acid grade 7) | Electricity | One formed plant after Mekanism's design (no jar): ore washed with oxygen gives ×3; an Oritech pump on the outer end of the manifold enables hydrochloric acid for ×4 (#2490 M10) | Wash with gas | [#2340](https://github.com/cybersicilian/exilecraft/issues/2340): written (`chemistry/gaswash/GasWashPlant`), not compiled |
| Deployer | 1–3 | Rotation | Reuse a magnet on black sand for iron oxide | Separate | #3861 |
| Grinder and Centrifuge | 7 | Electricity | Whole or crushed feed, water or sulfuric acid, selective roast and foundry | Concentrate | #3861 |
| Dissolving plant | 9 | Electricity | Calcined alumina to aluminium dust at 1:1. Optional wolframite and bauxite tags depend on deposit providers. Sintering tungsten into carbide is the materials ladder's (#1080). Written (`chemistry/dissolving/DissolvingPlant`), not compiled; the Moon's ore rows are #943's | Dissolve | [#2343](https://github.com/cybersicilian/exilecraft/issues/2343) |
| Flotation and Roasting | Lab ring 2 | Heat | Fish oil, water, two crushed lead or zinc in the tub and hearth give three oxide dusts | Concentrate | #3861 |
| Electrolysis | Lab ring 7 | Electricity | Leach nickel in hydrochloric acid, then recover metal and chlorine | Refine | Lab |

The parts of the built dressing rungs (`exile_core` `dressing/`, #2336):

- **Spalling stone** (`exile_core:spalling_stone`): five cobblestone and a flint, at the stump.
  - A raw ore (`#c:raw_materials`) lies on the face as a `Worktop` item. Each use of any hammer
    (`#exile_core:forming_hammers`) is one blow, and four blows break it into crushed ore and a gravel of gangue.
    The hammer wears by one.
  - Each ore costs 3 calories and gives 1.5 Mining XP. A townsperson works it through `SpallingStoneBlock.WORK`.
- **Rocker box** (`exile_core:rocker_box`): a woven screen between two planks, three planks beneath and a wooden peg under each end.
  - It works only with water beside it, on any side or under it.
  - A crushed ore (`#create:crushed_raw_materials`) is tipped into the hopper. A horizontal flow advances two strokes per use, still water one.
  - No tool. Each ore costs 2 calories and gives 1 Mining XP.
- **Crank stamp mill** (`exile_core:crank_stamp_mill`): two logs, a stick, two copper ingots, a cordage and three
  cobblestone.
  - It is the crank sawmill's pattern: a crank, a tray, and a mortar box that takes a stack. Three turns an ore give
    crushed ore and a gravel.
  - Funnels feed it and empty it, and a deployer or a townsperson can turn the crank.
### Ore Ownership and Checks

[#3861](https://github.com/cybersicilian/exilecraft/issues/3861) connects the family manifest and industrial supplements through `tools/progression/ore_processing.py`. Run it after provider generation. The emitted `exile/ore_processing` table names the raw stock, crushed stock, guaranteed wash, canonical metal, eligible gas feeds and exact Create operations. Cassiterite drops oxide and has a wash route for existing crushed tin. A missing or changed primary recipe stops hand work. Machine-only trace rolls stay on the powered line.

| Feed | Decision | Verification |
| --- | --- | --- |
| Raw or crushed Fe, Cu, Ni, Au, Pt | Grinder gives 1 + 6/9 or 1 + 3/9 clumps. Centrifuge each once. Roast Fe, Cu and Ni to oxide with sulfur dioxide capture. Reduce 2 for 3. | Six whole pieces give 15 principal ingots. Six crushed give 12. Count secondary metals separately. |
| Lead and zinc | Retort captures sulfur dioxide from raw ore. Flotation takes crushed stock. Both spend two for three oxide, then two oxide and charcoal for two ingots before perks. | Check heat, workshop ring, bucket, feed and final identity. |
| Gas wash | Require a listed ore or raw piece with a single matching furnace metal. No processed stock, fuel, gem or uranium. Keep the grade fitting. | No crushed output from an ore-block grinder may become a fresh gas charge. |
| Tinkers and IE | Stop at compatible stock. Tinkers owns pouring and forging. IE owns blast steel and recoverable slag. MineTorio uses common iron plates. | Keep casting IDs and inventories. Check slag glass and competing refinement cuts. |
| Special deposits | Keep native prismium dust for the veil, spent-fuel chemistry for reactor products and platinum out of ordinary nickel. Preserve the existing titanium and lithium owners. | The Moon ore tags can be empty. Clay through hydroxide and alumina supplies a separate working feed to the late plant. |

Run `python3 tools/progression/check_ore_processing.py --index PATH` against the full provider index and `python3 tools/progression/test_ore_processing.py` for mutation tests. The checker resolves item and tag collisions in single-input ore operations and bounds homogeneous metal recovery in nugget units. Dynamic machine code, perk outcomes, generated tags at runtime and fluid transfer still require the combined pack. Run `DressingGameTest`, the lab and plant tests there, then check remote Ledger sync and player interaction after reload.

### Metal Stock, Wire and Fasteners

| Stage | Act | Power | Work | Action | Implementation |
| --- | --- | --- | --- | --- | --- |
| Hand Tools | 0+ | Hand | File one ingot for one rod. Snip one sheet for one wire. File a metal rod for two sets of screws. | Work stock with a reusable tool | [#3830](https://github.com/cybersicilian/exilecraft/issues/3830) |
| Stone Anvil | 0+ | Hammer | Six blows on a cold ingot make one sheet. | Beat | `stock/Beating` |
| Bench Vise | 0+ | Hand | Five pulls draw two rods per ingot or two wires per plate. Four file strokes thread one rod into four sets of screws. | Draw or file | `stock/BenchViseBlock` |
| Drawing Bench | 1 | Crank | Work a stack of ingots into plates or plates into wire. | Three turns per piece | `stock/DrawingBenchBlock` |
| Press, Rolling Mill and Saw | 1+ | Rotation | Press ingots to sheets. Roll ingots to rods and plates to wire. Saw rods into screws. | Feed | Create and Crafts & Additions |
| **Machine shop** | 4 (laser grade 7) | Electricity, then beam | One formed shop: a bar rack, a lathe and parts bins. A pass of ingots is cut to the plan set on its panel, plates, rods, wire or screws, or a kit of all four in one pass. At its Act 7 grade it cuts with a beam, from sheet and bar as well as ingots | Plan the parts | [#2337](https://github.com/cybersicilian/exilecraft/issues/2337): written (`stock/MachineShop`), not compiled |

The hand grid needs no vise. A powered operation can save time, material, wear or a separate
fitting step. The generator in `tools/progression/workshop_stock.py` ties hand recipes and casts to
the same owners as Almost Unified. Its rod tag excludes wooden sticks, special rods and rebar.
The vise, the file and the powered saw all thread the same metal rods into `satiscraftory:screws`.

The anvil takes only press results that are plates. For a rod or wire, `stock/MetalStock` checks
the rolling result's form before falling back to a matching powered cut. Aluminium rolls into
airframe sheet and saws into rods. The vise and machine shop can therefore draw its rods without
ever delivering sheet for a rod order. The gunsmith's vise remains a separate assembly station.

- **Machine shop** (`exile/multiblocks/machine_shop.json`, #2337): two bench vises as the bar rack, the crank drawing
  bench as the lathe (the controller), two parts bins (barrels or crafting tables), a copper block behind the lathe as
  the power part, on a polished andesite or andesite-casing frame; struck with any hammer. The lower rungs' own
  blocks build it, as sawhorses build the lumber mill.
  - Code: `exile_core` `stock/MachineShop`, with `Machining` (the cut), `ShopPanel` (Plan: plates, rods, wire,
    screws, kit) and `ShopItems` (funnels on the rack and the bins). It runs on `FormedEnergyFaces` and `FormedStock`,
    as the lumber mill does.
  - A pass of up to eight pieces every five seconds (upgrades: speed, jobs, capacity, draw); each piece costs 600 FE.
    The rack holds one metal at a time, 256 pieces.
  - The plan shares the pass among the parts (`rules/work/PartsPlan`): a kit of eight ingots is two as plates, two as
    rods, two as wire and two as screws. Each part is made by the steps the lower rungs make by hand, read from the
    same recipes (`MetalStock`): a plate is the press's, a rod the rolling mill's, wire the rolling mill's of the
    pressed plate, screws four a rolled rod. No yield over the machines (`Stock.MACHINE_SHOP`, 1/1): the shop's gain
    is the plan. A metal with no recipe for a step keeps that share as the nearest form it reaches.
  - **Laser cutting** (Act 7). Place an Enderic Laser directly above the lathe. The rack then accepts plates
    for wire and metal rods for screws. Removing the laser leaves those pieces on the rack until you replace it
    or take the stock back. The Gas Wash Plant uses an Oritech pump at the manifold for its own acid route.
  - Tests: `stock/MachineShopGameTest` (skips without Create's press recipe for iron) and `PartsPlanTest`. The formed
    model is `tools/multiblocks/formed_models.py`'s (`machine_shop`: the chuck turns, bar lies in it while it works).

### Grain (built through the rotation rung)

| Rung | Act | Power | Setup | State |
| --- | --- | --- | --- | --- |
| Mortar and pestle | 0 | Hand | A flour grain on the Prep Table, six strokes to flour (`food/kitchen/Handwork`) | Built |
| **Quern** | 1 | Crank | A stack of grain in the eye of a rotary quern (`exile_core:quern`); two turns of the handle a grain; the flour runs into the tray; hoppers, funnels, a deployer and townsfolk work it | **Built**, not yet compiled ([#2331](https://github.com/cybersicilian/exilecraft/issues/2331), `quern/`) |
| Millstone | 3 | Rotation | Create's | Create |

- Wheat, barley, oats, rye, millet, sorghum, amaranth and quinoa share the [flour routes](variant-supplies.md).
  Three grains with flint give two flour. The mortar and quern give one per grain. Powered milling can give
  extra flour. Corn, rice and sticky rice retain their oil recipes.
- Build the **Quern** (`exile_core:quern`) with a stick, four rough stones and two logs.
  - It is the crank stamp mill's pattern: a handle, a tray, and an eye that takes a stack. A grain is an item in
    `#exile_core:quern_grain` (the cereal crops) and gives what `create:milling` guarantees for it (`quern/Grinding`,
    `rules/work/Grain`), so the millstone keeps its chance extras and no rung beats it on yield.
  - Two turns a grain, 1 calorie and 0.5 Cooking XP each. No factory rung: bread is the bakery's and the Farm's
    work from Act 3 on, and a flour mill building would be a second job for the millstone (rule 1).
  - Tests: `quern/QuernGameTest` (two wheat fed through its handler come out of the tray as the millstone's flour)
    and `GrainTest`. Block art is owed (the models use vanilla textures).

### Fibre (the textile ladder owns it)

The textile station ladder ([#2135](https://github.com/cybersicilian/exilecraft/issues/2135), crafting-stations.md §
Textile) already runs from hand loom to spinning wheel by crank to power loom on rotation. No second ladder is made. If
fibre needs a preparation rung (retting and breaking flax or hemp before spinning), it goes on #2135.

## The parts pouch

Ian, 2026-12-06, replacing the parts bin he had kept by card the day before: "reuse bundles code for parts pouches,
and when crafting, craft from bundles inside of storage. We won't use vanilla bundles", then "let's just have one
pouch, and it should hold up to 512 'small items' like screws, gemstones, etc."

- **The item:** one Parts Pouch (`exile_core:parts_pouch`), vanilla's bundle with a different fill rule. It holds up
  to 512 small items of any mix, counted by item, where a bundle holds 64 by weight. Right-click puts in and takes out
  as a bundle does, and use tips it out. The tooltip grid, saved form and drop-when-destroyed are the bundle's own
  (`BUNDLE_CONTENTS`). Vanilla's bundle stays hidden.
- **What fits:** `#exile_core:small_items`: `#c:gems`, `#c:nuggets`, and the screws, bolts, rivets and springs the
  metal stock ladder makes (#2337) as `#c:screws`, `#c:bolts`, `#c:rivets`, `#c:springs`. A pouch never holds a pouch.
- **Serving:** a pouch carried, or lying in a chest, crate, basket or a pack animal's pack, is storage of its own
  (`storage/pouch/Pouches`). Craft-from-nearby (`RecipeRack.sources`), workshop stations (`WorkshopScanner.sources`),
  the nearby panel and `StockpileAccess` (towns, porters) all read and draw from it, so the screws come straight out
  of the pouch in the chest by the bench.
- **When:** Act 0, from hide and cordage at the stump, since gems and nuggets turn up from the start.

The parts bin's *file by form* cabinet is dropped; the pouch does its job with less ([#2338](https://github.com/cybersicilian/exilecraft/issues/2338)).

## Tracking

The umbrella issue ([#2331](https://github.com/cybersicilian/exilecraft/issues/2331)) and one issue per open rung are listed in [design-calls-processing.md](design-calls-processing.md)
§ Issues and in HANDOFF.md's Open work.
