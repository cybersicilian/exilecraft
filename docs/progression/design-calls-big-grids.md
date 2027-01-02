# Designing Large Crafting Grids (#700)

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over the 60 KB file budget.

## Designing Later Assemblies

Start with parts players already know how to make. As their workshops grow, combine those
parts into a working assembly. A player should be able to point to the joint, feed path or housing and
explain why it sits there. Keep hands-on artisan processes at their own stations.

| Recipe Act | First Suitable Bench | Price per New Cell | Example Layout |
| --- | --- | --- | --- |
| 2–4 | Workbench in a Joinery, 4×4 | 2 topaz beads | The [Mechanical Arm](../../tools/progression/big_recipes/create.json) uses a corner cogwheel to join horizontal and vertical runs of brass plate. |
| 5–7 | Engineering Bench, 5×5 | 2 sapphire beads | The [Inscriber](../../tools/progression/big_recipes/ae2.json) uses a 5×3 frame with a press above an open feed slot and a steel bed below. |
| 8+ | Formed Grand Assembly Table, 6×6 | 1 diamond bead | The [ME Quantum Link Chamber](../../tools/progression/big_recipes/ae2.json) surrounds a 2×2 core of processors and prometheum with a glass and fluix pearl frame. |

The [Joinery ladder](../../mods/exile-core/src/main/resources/data/exile_core/exile/station_ladders/joinery.json)
places the Grand Assembly Table in Act 7. The first recipes that span six cells arrive in
Act 8 in this recipe set. A novice can fit the entire surface and craft any pattern it holds.
Buy only the cells the pattern needs. The station keeps them for everyone who uses it.

- **Sketch the mechanism.** The longer side of the trimmed pattern sets the ring. A 6×3 beam and a 6×6
  housing both use ring 6. Leave useful openings for jaws, bays or moving parts. Only occupied positions
  need inlaid cells. Test the pattern and its mirror on a partly inlaid grid. The Quantum Link Chamber,
  for example, uses 24 of the 36 positions.
- **Trace the build order.** Ensure the earlier bench can make its upgrade, and every part is obtainable
  by the assembly's act. Check for alternate hand recipes that bypass the larger bench.
- **Check both routes.** In the [spec](../../tools/progression/big_recipes/), use `why` to explain what
  the larger shape does. Run `python3 -B tools/progression/big_recipes.py --check --index pack-run/content-index`
  with a current index to check the hand recipe, Create pattern, ingredients and Ledger station.

## Mechanical Crafters

Learn the pattern at the bench, then lay out its ingredients on a connected wall of Mechanical Crafters.
Use Crafter Slot Covers for empty cells inside the shape. Point the rows toward one column and feed
that column to a single output. Both horizontal orientations work. The machine makes the base batch.
For example, the Duratium Machine Frame uses a 6×6 wall with four covers in the centre and yields 12 frames.

When Create loads, [LargeGridRecipes](../../mods/exile-core/src/main/java/com/cybersicilian/exile_core/crafting/rules/LargeGridRecipes.java)
fills in missing mechanical recipes for ordinary `exile_core:shaped` grids spanning four to six cells
on either axis. This runs after stock adjustments. It preserves authored partners, recipe cuts and
conditions. Both routes use the hand recipe ID for learning and first-run credit, including when Create
tries its mechanical lookup after declining a regular craft. Keep custom assembly logic in its own serializer.

Run `LargeGridRecipesTest` for dimension boundaries and `expandedGridsRunInMechanicalCrafters` with
Create in the combined pack for loaded shapes, mirrors, owner checks and 6×6 results.

## AE2 Autocrafting

At an ME Pattern Encoding Terminal, leave the output slot empty and choose the expanded recipe in
the Ledger. Encoding takes one Blank Pattern from the terminal or network. Put the resulting Assembly
Pattern in a Pattern Provider facing a Molecular Assembler or use an ExtendedAE Assembler Matrix.
The machine owner must know the original hand recipe. The ME Crafting Terminal still uses a 3×3 grid.

The Ledger can encode one recipe or a batch. For each ingredient the terminal chooses the most
abundant stored option, then a craftable option, then the first valid option. That choice stays fixed
until you encode a new pattern. Repeated parts share stacks up to each item's stack limit. A layout
that needs more than nine stacks leaves the blank untouched.

The pattern records every cell of the loaded `exile_core:shaped` recipe, including gaps and fitted
parts. The assembler checks the full layout and makes the hand recipe's base batch, including container
returns. Run `PackedGridTest` for slot and quantity checks and `expandedPatternsReachTheAssembler` in
the combined pack for saved patterns, loaded recipes, owner checks and powered 6×6 crafting.

## Workshop Autocrafting

The Wixie, Create logistics and Oritech use the same expanded hand patterns as the benches. Learn
the hand recipe first. The summoner owns the Wixie’s cauldron. The builder owns the Assembler.

| System | How to Run a Batch |
| --- | --- |
| Wixie | Put a sample on a linked pedestal. Supply Source and all the parts in linked stores. The Wixie gathers the parts and drops the result and empty containers. Use a Wixie Charm on an older, unowned cauldron to bind it. |
| Stock Keeper | Start with an empty order. Choose the expanded recipe in the Ledger and use Fill. Check the destination and send the order. |
| Factory Gauge | Connect the ingredient gauges to the output gauge. Enable crafting and set the delivery address. Each linked ingredient can supply multiple cells. |
| Repackager | Combine split deliveries before feeding a machine. Each package carries one whole layout, including gaps, with repeated parts stacked together. |
| Mechanical Crafters | Unpack into a connected wall the size of the pattern. Cover the gaps. |
| Oritech Assembler | Feed the sealed crafting package directly into an input. Keep it sealed until the machine consumes it. The machine uses its normal power and upgrades, puts the product in its output and drops empty containers above the machine. |

The Assembler requires the order and the exact contents of one batch. It leaves partial, surplus,
ambiguous and unlearned orders intact. Ordinary loose-input recipes retain their own timings.
Expanded batches take 144 base ticks, the same as the Flux Gate. Package capacity is nine physical
stacks. The current 268 layouts fit. Dedicated machine recipes and disabled machines keep their
existing progression rules.

Run `AssemblyStockTest`, `wixieLearnsExpandedRecipes`, `torchWorkshop` and `expandedOrdersKeepEveryPart`.
In the combined pack, send a narrow order and a 6×6 order through the Repackager. Check a powered
Assembler with and without the pattern, with a blocked output and with power cut midway. Check the
gauge preview and the Ledger order before sending.

## Machinery and Assemblies

The machinery pass expands 140 small crafting recipes for 138 items. The two additional paths are
the alternate Auxiliary Processing Chamber and the Quarry Addon for installations without a Laser Mirror.
The Workbench takes 25 of the patterns, the Engineering Bench takes 43 and the Grand Assembly Table
takes 72. The numbers count shapes, including both quarry configurations. Create can repeat each shape
at its original batch size.

| Assembly | Width × Height | How to Read It |
| --- | --- | --- |
| [Mechanical Crafter](../../tools/progression/big_recipes/create.json) | 4×2 | The Crafting Stump and casing sit above a transfer pawl and a driven pair of gears. One batch makes three crafters. |
| [Oritech Motor](../../tools/progression/big_recipes/oritech.json) | 5×4 | A shaft crosses a steel gear between nickel poles. The precision mechanism and two coil banks sit on the same axis. This motor fits the bench that makes the Grand Assembly Table. |
| [Decompression Chamber](../../tools/progression/big_recipes/create_submarine.json) | 5×5 | Twin valves flank a pump. Bronze protects the wet end and a glazed opening surrounds the pump. |
| [Carbide Drill Head](../../tools/progression/big_recipes/exile_core.json) | 3×6 | Three carbide teeth lead into a steel shank. Two rods brace the gear above the drive shaft. |
| [Accelerator Ring](../../tools/progression/big_recipes/oritech_assemblies.json) | 6×6 | The steel crown and glass sides leave a clear 4×4 beam path. The superconductor and control torch share the lower rail. |
| [Dragonforge Cores](../../tools/progression/big_recipes/iceandfire.json) | 6×6 | Eight matching bricks and a steel frame surround one fitted throat and a kiln hatch. Fire, ice and lightning each use their own throat. |

An earlier mechanism often supplies the centre of the new shape. Choose materials by
[their job](material-roles.md). Copper carries current, bronze protects wet surfaces, steel supports
moving loads and silver reflects light. When a part is unavailable at the right act, look for an existing
component with the same function. The fragment forge uses a crushing wheel and the kinetic battery
uses lead and a large cogwheel.

### When a Small Recipe Still Fits

- Keep early tools, common stock, plain casings, basic cells, cable conversions and simple fittings compact.
  A starter bench must remain buildable on the preceding grid. The three upgrades need only 3×3, 4×4 and 5×5.
- Keep the serializer for a repair or upgrade that carries the original device's data. For instance, adding
  a peripheral to a Pocket Computer preserves the computer. The initial build uses a 3×4 pattern.
- A small upgrade can consume an already assembled device. The wireless crafting and pattern encoding
  upgrades both start from a working wireless terminal. The direct builds share a 3×6 handset layout.
- Keep dedicated stations, rituals, fusion, powered-only recipes and multiblock construction on their own
  paths. The large pattern describes the parts players actually assemble in the grid.

### Keeping Both Routes in Sync

1. Edit [the recipe specs](../../tools/progression/big_recipes/). Keep the original recipe ID so the
   pack replaces the small recipe even for a locally built mod. Use `remove` for redundant mirrors.
   Give a genuinely different bill its own ID and `alternate_of` naming the primary recipe. Match
   its output, batch size and ring. Both versions of the Auxiliary Processing Chamber use two motors,
   a shaft and the same footprint.
2. Keep prerequisites available. Both Pattern Providers arrive in Act 8, so their ME Pattern Access
   Terminal also belongs there. The Act 7 Neural Jack connects directly through formation and
   annihilation cores. The Cyberspace Store uses the surviving 4k component. Wireless receivers
   remain an Act 9 part.
3. The generator applies `requires` and NeoForge `conditions` to both recipes. The Quarry Addon uses
   lead glass above silver on upstream Oritech. Where a Laser Mirror exists, that optic takes its place.
   Either route keeps the two motors and the same guide rods.
4. Preserve the swaps in [the parts list](../../tools/progression/gtnh.json). Its generator checks
   those ingredients and leaves the large layout to [the grid generator](../../tools/progression/big_recipes.py).
   For a [fitted installation](../../mods/exile-core/src/main/resources/assets/exile_core/installations.json),
   register both the original ID and its `exile_core:mechanical/<mod>/<path>` partner. Preserve the stock key
   and its count so the server charges the same fitting either way.
5. Give each item an exact Ledger row. Run `python3 -B tools/progression/big_recipes.py` and regenerate
   the progression data from the Ledger. Review both the source and generated changes. Run the indexed
   check above, `python3 -B tools/progression/test_big_recipes.py` and
   `python3 -B tools/progression/test_quarry_routes.py`. Check the installation catalogue against the
   pack jars and compare station collisions with the starting pack.
