# Design calls: big grids (#700)

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over the 60 KB file budget.

## crafting: big-grid recipes for key tech items (#700)

Sensible defaults for the content side of the bible's "The grid". Source of truth: `tools/progression/big_recipes/<mod>.json`;
`tools/progression/big_recipes.py` writes the data pack and ledger, and `--check --index DIR` holds them to the rules.

1. **Key items only: 116 recipes in 24 spec files** (`tools/progression/big_recipes/`, counted 2026-12-06). That covers machines, multiblock controllers, gear parts (quickfiring
   mechanism, drill head, nozzle) and vanilla's beacon, conduit and respawn anchor. Decor, storage blocks, cables, buses,
   cells, intermediates, addons, machine cores and stat-tier upgrades (implant tables 2-5) keep their 3x3.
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
