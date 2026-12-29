# Designing Large Crafting Grids (#700)

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over the 60 KB file budget.

## Designing Later Assemblies

Start with parts players already know how to make. As their skills and benches improve, combine those
parts into a working assembly. A player should be able to point to the joint, feed path or housing and
explain why it sits there. Keep hands-on artisan processes at their own stations.

| Recipe Act | First Suitable Bench | Skill to Inlay the Outer Cells | Example Layout |
| --- | --- | --- | --- |
| 2–4 | Workbench in a Joinery, 4×4 | Construction 20 | The [Mechanical Arm](../../tools/progression/big_recipes/create.json) uses a corner cogwheel to join horizontal and vertical runs of brass plate. |
| 5–7 | Engineering Bench, 5×5 | Engineering 45 | The [Inscriber](../../tools/progression/big_recipes/ae2.json) uses a 5×3 frame with a press above an open feed slot and a steel bed below. |
| 8+ | Formed Grand Assembly Table, 6×6 | Engineering 70 | The [ME Quantum Link Chamber](../../tools/progression/big_recipes/ae2.json) surrounds a 2×2 core of processors and prometheum with a glass and fluix pearl frame. |

The [Joinery ladder](../../mods/exile-core/src/main/resources/data/exile_core/exile/station_ladders/joinery.json)
places the Grand Assembly Table in Act 7. The first recipes that span six cells arrive in
Act 8 in this recipe set. The listed skills govern buying cells at each bench. A recipe may have its own
skill target.

- **Sketch the mechanism.** The longer side of the trimmed pattern sets the ring. A 6×3 beam and a 6×6
  housing both use ring 6. Leave useful openings for jaws, bays or moving parts. Only occupied positions
  need inlaid cells. Test the pattern and its mirror on a partly inlaid grid. The Quantum Link Chamber,
  for example, uses 24 of the 36 positions.
- **Trace the build order.** Ensure the earlier bench can make its upgrade, and every part is obtainable
  by the assembly's act. Check for alternate hand recipes that bypass the larger bench.
- **Check both routes.** In the [spec](../../tools/progression/big_recipes/), use `why` to explain what
  the larger shape does. Run `python3 -B tools/progression/big_recipes.py --check --index pack-run/content-index`
  with a current index to check the hand recipe, Create pattern, ingredients and Ledger station.

## Key Technology Recipes (#700)

Edit `tools/progression/big_recipes/<mod>.json` and run [the generator](../../tools/progression/big_recipes.py)
to write the data pack and ledger. Review the resulting diff before committing.

1. **Key items.** The original pass covered machines, multiblock controllers, gear parts (quickfiring
   mechanism, drill head, nozzle) and the beacon, conduit and respawn anchor. Most decor, storage blocks, cables,
   buses, cells, intermediates, add-ons, machine cores and simple upgrades still fit a 3×3 grid.
2. **Rings follow the item's ledger act**: Acts 2-4 use ring 4 (workbench), 5-7 ring 5 (engineering bench), and 8+
   ring 6 (grand assembly table). The ledger `station` follows the ring. The bench comes from the ring, never from a
   station file.
3. **Shapes vary within each act**: wide (4x3, 5x3, 6x3, 6x2), tall (3x4, 3x6, 4x5), full squares with holes (the AE2
   controller is 5x5, the quantum link a hollow 6x6), and one diagonal (the ore-excavation drill, 6x6).
4. **More parts, chosen by material role** (material-roles.md). Each recipe keeps the jar's ingredients and adds one to
   three parts from its own act or earlier. Examples: lead for weights and batteries, bronze for vats and
   water-facing parts, cast iron for engine blocks, steel for drill heads and pylons, silver for optics, platinum for
   electrodes and catalysts, prometheum for wireless and quantum parts.
5. **Act fixes.** The fragment forge's Act 8 flux gate becomes a Create crushing wheel, and the kinetic battery's Act 3
   redstone becomes lead and a large cogwheel.
6. **One recipe per item.** Other 3x3s that made a retooled item are removed in
   `exile_core/exile/recipe_rules/big_grid.json`: Oritech's three `*alt` recipes, Big Cannons' mirrored welder and
   Tinkers' beacon.
7. **Every big recipe is also Create mechanical crafting at base cost** (`exile_core:mechanical/<mod>/...`, mirrored,
   loads only with Create).
8. **Skipped for now:**
   - Hook rows: their replacement isn't built yet.
   - Create Enchantment Industry: magic family, with the Arcana bench follow-up.
   - TFMG: only its materials are kept. EnderIO: conduits only.
   - Tide and Sophisticated upgrades: no machines.
   - Crafts & Additions' motor and alternator: already mechanical crafting.
   - Alex's Caves nuclear furnace and quarry: their Act 2 rows already ask for Act 5 uranium and Act 6 diamond; the
     depths family should settle their acts first.
