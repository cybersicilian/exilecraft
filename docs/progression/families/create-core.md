# create-core: Create and its kinetics, logistics and utility addons

Auditor pass, 29 Nov 2026; wave 2 the same day. Ledger: `docs/progression/ledger/create-core.csv` (880 rows, every item and block of the
family's 20 namespaces covered; `build.py --check --coverage create-core` reports 0 errors and 0 uncovered).
Mods: create, create_connected, gnkinetics, petrolsparts, petrolpark, createcasing, create_mixed_casing,
create_power_loader, create_mobile_packages, frogport_overhaul, create_pattern_schematics, createschematicchecker,
smart_bounds, extendedwrenches, create_things_and_misc, create_dragons_plus, createcobblestone,
create_ultimate_factory, mechanicals, struts.

## What was checked

- Every recipe of the 20 jars (about 3,900), with acts worked out by propagating each recipe's inputs through the
  act table (iron and zinc 1, gold 2, bronze and lapis 3, obsidian, steel and the Nether 4, netherite 5, sculk 6,
  the End 8), then corrected by hand.
- Every infinite loop that runs off the cobblestone generator, lava or a renewable crop (washing, crushing, haunting,
  Ultimate Factory's compacting).
- Loot: the family has only block loot (self-drops) plus Petrolpark's developer-badge tables; nothing to change.
  Experience nuggets were the only out-of-rule drop (from crushing).
- Worldgen: only Create's zinc and striated layers, both world generation's (`datapacks/exile-ores`, untouched).
- Every config key set below exists in `pack-run/server/config/`.

## Act ladder

| Act | What opens |
| --- | --- |
| 0 | Andesite alloy (copper or iron nuggets), shafts, cogs, gearboxes, water wheels, windmills, hand crank, belts, basin, depot, millstone, andesite funnels and tunnels, contraptions (bearings, pistons, chassis), copper casing, spout, wrench (copper), schematic table, seats, sails, table cloths, palette stone decor, Encased wood and andesite variants, gear sets (Gears n' Kinetics, Petrol's Parts) |
| 1 | Iron and zinc: press, mixer, fan (washing, smoking, blasting), saw, drill, harvester, plough, deployer, pipes, tanks, pumps, chutes. Brass (heated mixing on the new coal-fired burner), crushing wheels, mechanical crafters, electron tubes (quartz from milled diorite), brass funnels and tunnels, display links, schematicannon, the cobblestone generator |
| 2 | Gold: precision mechanism, so mechanical arms, steam engines and whistles, speed controllers, weighted ejectors, toolboxes, goggles (hook), kinetic batteries |
| 3 | Bronze: item vaults and Create: Connected's item silos (the storage ladder) |
| 4 | Obsidian, steel, the Nether: schedules, package logistics (packagers with steel, frogports, stock links and tickers, factory gauges, postboxes, robo bees), redstone links (glowstone), blaze cakes (Superheated), haunting, brass chunk loader on trains |
| 5 | Cobalt: trains (R2). Train casing is brass casing with a cobalt ingot; track takes a cobalt nugget; stations, signals, observers, controls and bogeys follow the casing. Wand of symmetry |
| 6-8 | sculk catalysts and radar (6), wither catalyst (7), dragon's breath and ending (8) |

## What the data pack, configs and Core data change

Data pack `datapacks/exile-progression/data/{create,create_connected,create_dragons_plus,create_power_loader,create_things_and_misc,create_ultimate_factory}/recipe/` (282 files):

- Rewritten: andesite alloy (crafting and mixing accept `#c:nuggets/copper`), brass mixing (2 copper + 1 zinc makes
  3, the materials table's Cu2Zn), wrench (copper ingots, not gold sheet), empty blaze burner (iron round a campfire,
  not netherrack), item vault (+ `#c:ingots/bronze`), packager (+ `#c:ingots/steel`), redstone link
  (+ `#c:dusts/glowstone`), washed gravel (no iron nugget).
- New: `create:crafting/kinetics/blaze_burner_from_coal` (empty burner + coal block), `create:milling/diorite` and
  `diorite_recycling` (quartz moved from crushing to milling so the millstone reaches it before the Nether).
- Experience nuggets stripped from 160 Create recipes (crushing ores and the rest).
- Removed: 32 Create recipes (gear, XP blocks, second recipes, infinite lava and soul sand), 29 of Ultimate Factory's
  37, 4 Dragons Plus freezing recipes, Things and Misc gear, XP and Mending items, the andesite chunk loader, the
  item silo's direct recipe.
- Things and Misc: 26 recipes fixed to load on 1.21.1 (results used `item` and sails used empty `forge:` tags).
  Unverified in game.

Configs (only changed keys, each with its reason):

- `pack/config/create-server.toml`: `[logistics] seatHostileMobs = false` (world generation's `[fluids]` key kept).
- `pack/config/create_power_loader-server.toml`: every mode of both loaders off (`enableStatic`, `enableContraption`, `enableTrain`, `enableStation`), #72.
- `pack/config/create_mobile_packages-server.toml`: `beeMaxDistance = 256` and `beeSpeed = 6`. Keep `portToPort` on and `allowRoboBeeSpawnPackageTransport` off so the sending port checks the range.
- `pack/config/petrolsparts-server.toml`: `superHeatedMinSpeedDifference = 1024` (belt and braces: the friction heater itself is cut, rule 2, #432).
- `pack/config/petrolsparts-common.toml`: `pneumaticTube = false`.
- `pack/config/createcobblestone-common.toml`: basalt, limestone and scoria generators off (cobble and stone stay).
- `pack/config/create_connected-common.toml`: `copycats = false` (Copycats+ owns copycats).
- `pack/config/create_dragons_plus-common.toml`: dragon's-breath dripstone duplication off; dye-and-lava concrete off.

Exile Core data:

- `machine_xp/create.json`: 13 more Create blocks (vault, hatch, display board, factory gauge, requester, controls...).
- New `machine_xp/` files: createcasing (143 variants pay as their Create base), create_mixed_casing (46 gearboxes),
  create_connected, gnkinetics, petrolsparts, create_dragons_plus, createcobblestone, create_power_loader,
  create_mobile_packages, create_things_and_misc.
- `furniture/create.json`: toolboxes moved to Act 2 (gold sheet), seats to Act 0; postboxes, table cloths, nixie
  tubes, cuckoo clock, lamp, bells and placard added (every dye). New `furniture/create_things_and_misc.json` (neon).
- New `foods/create.json`: chocolate bar, glazed berries, honeyed apple, sweet roll, builder's tea (first drafts).

## Cuts and what replaces them

Full list in the ledger and `cuts.md`. The groups: Create's backtanks, diving gear, potato cannon, extendo grip and
cardboard armor and sword (Tinkers gear and modifiers); Things and Misc knives, sticky boots and spout guns (Tinkers);
experience nuggets and blocks, experience sheet, Mending rune (Resonance, Tinkers repair); Create: Connected copycats
(Copycats+); Petrol's pneumatic tube (belts, chutes, chain conveyors); the andesite chunk loader (towns and Outpost
Deeds); the netherite whistle (the portable whistle); second recipes and infinite loops in Create, Ultimate Factory
and Dragons Plus (the world source of each output). Petrolpark's shared library content, badges, creative items,
legacy chromatic items and Encased's creative, radiance, shadow steel, chorium and slicer variants are hidden.

## Hooks needed (each can become an issue)

1. **Coal burner look.** What: the crafted blaze burner shows a blaze. Why: it now burns coal from Act 1; the blaze
   is Act 4. Where: resource pack (#32), `create:blaze_burner`. Done when it reads as a coal burner until fed a cake.
2. **Goggles to a Tinkers modifier.** What: a helmet modifier that shows Create's kinetic readouts. Why: gear rule 6.
   Where: Exile Tinkers; then hide `create:goggles` and `create_things_and_misc:magnifying_glass`. Done when the
   modifier works and both items are cut in the ledger.
3. **Crafting blueprint.** What: hide `create:crafting_blueprint` once stations exist. Why: it crafts with no
   station. Where: Core #20. Done when the row is `cut`.
4. **Redstone logic to wiring.** What: Create's pulse repeater, extender and timer, latches and contact, Connected's
   sequenced pulse generator, Petrol's redstone transmission and programmer. Why: wiring replaces redstone. Where:
   Core #22. Done when wiring has gates and timers and these rows are `cut`.
5. **Patterns for automation.** What: mechanical crafters (and Encased variants) need a learned pattern and work at
   base cost. Why: automation runs only what the player has learned. Where: Core #22. Done when an unlearned recipe won't run in a crafter.
6. **Chunk budget.** Settled 2026-11-29 (#72): no hook. Both Power Loader loaders are cut (recipes removed, every mode
   off by config), because nothing needs them: Create trains run through unloaded chunks on the rail graph, and their
   stations sit in towns or under Outpost Deeds. The chunk-loading pack test (#31) checks that only towns and deeds
   keep chunks.
7. **Engineering first runs.** What: mixins into Create's processing block entities (press, mixer, fan, crafter,
   deployer, crushing wheel, millstone, spout, burner, steam engine, schematicannon) calling
   `MachineBuilding.firstRun`. Why: wiring.md pays x5 Engineering on a machine's first run. Encased variants share
   the same block entities. Where: #81. Done when a first press
   recipe pays x5 Engineering.
8. **Blocks stay out of vaults.** What: item vaults, item silos and toolboxes refuse placeable blocks. Why: storage
   rule (blocks go in the world, not in a box). Where: Core #16. Done when a vault rejects a placeable block.
   Done (#919): Core's `CreateStoreBlocksMixin` (vault and silo handlers) and `ToolboxBlocksMixin`, checked by
   `CreateStoresGameTest`.
9. **Rubber belts.** What: the belt recipe uses dried kelp until raw rubber exists (materials table). Why: belts are
   rubber in the materials table. Where:
   materials, then a recipe change here. Done when belts take `#c:` raw rubber.

Engineering XP gaps against `docs/wiring.md`: first runs (hook 7) are still TODO for all of Create; train assembly,
first schedule run and contraption assembly pay nothing; schematicannon printing pays no Construction; machines on
moving contraptions (drills, saws, harvesters) pay nothing to Mining, Logging or Farming (fake players, by design).
Building pays for all 20 namespaces now.

## Requests to other families

- **materials:** washing recipes from `create:crushed_raw_{tin,lead,silver,nickel,aluminum,uranium,platinum}` to the
  unified nugget (Create's are compat-only for mods not in the pack); confirm `#c:ingots/bronze` and
  `#c:ingots/steel` unify (`oritech:biosteel_ingot` is in `c:ingots/steel`); the brass ratio is now 2:1 here; TFMG's
  limesand lost Ultimate Factory's limestone-crushing recipe; raw rubber for belts.
- **Metal-bearing stone** comes from the superheated Hydraulic Press even with the Overworld striated layers off.
  Each pair consumes two stone inputs, 500 mB lava and 100 mB milkshake. The four pairings are in the Create ledger.
  A Mechanical Generator alone can supply neither the lava nor the milkshake.
- **gear:** Tinkers modifiers to carry Create's ideas: kinetic readout (goggles), Respiration and Depth Strider on
  Tinkers armor (diving gear), Reach (extendo grip); a dagger for the cut knives.
- **decor:** keep Every Compat's Create module (windows for every wood); Create Wooden Sails and Things and Misc both
  add wood sails: hide one set (we keep Things and Misc's, which we fixed); Copycats+ now owns every copycat.
- **storage:** vaults Act 3 (bronze), logistics Act 4 (steel packager); a contraption's mounted vaults and chests count as nearby storage (#73).
- **vehicles:** trains now open at Act 5 (cobalt train casing, cobalt-nugget track, R2); match Steam 'n' Rails' track
  variants (one cobalt nugget each). The portable whistle is Act 4; the blaze balloon is cut (see Wave 2).
- **create-power:** steam engines are Act 2 (gold sheet), before Crafts and Additions at Act 3.
- **food:** check `foods/create.json` numbers; Create's dough to bread (smoker, campfire) is a second bread route.
- **magic / alchemy:** XP nuggets are gone from crushing; Create's mixer still brews potions (`allowBrewingInMixer`
  left on: "potion fluids are mixed in Create basins").

## Design calls

1. **Heated without a blaze.** Options: (a) a crafted coal-fired burner (empty burner + coal block); (b) a Core
   mixin that makes the lit (fire-only) burner count as Heated, fuelled. Recommend (a): data only, burns coal, and
   Superheated still needs a blaze cake from the Nether. Applied: (a).
2. **Experience nuggets.** Options: strip them; or turn them into a Resonance nugget. Recommend strip (Resonance is
   made by Arcana machines, not by crushing). Applied: stripped.
3. **Robo bees (Mobile Packages).** Options: cut with Oritech's drones; keep as local delivery. Recommend keep, capped
   to 256 blocks, at Act 4: physical, and trains stay the long-haul. Applied: keep, capped.
4. **Petrol's pneumatic tubes.** Options: cut (one item transport); keep as a Create-family carrier. Recommend cut.
   Applied: cut by config.
5. **The four striated stones.** Options: world generation places them as decor layers in the Act 1 ring (their
   crushing gives zinc, iron, gold and copper, so either keep that as an ore source in the ore table or strip it);
   or leave them unobtainable with their decor sets. Recommend placing them with metal crushing kept, owned by the
   ore table. Applied: left as is (rows at Act 1, no source).
6. **Create's table-cloth shops.** Options: keep (stock ticker shops, Act 4) beside Commons' shop counters; switch
   the shop use off; have Commons read them as counters. Recommend Commons reads them. Applied: kept.
7. **Gold gates the precision mechanism.** Arms, steam engines and speed controllers land at Act 2, not 1.
   Recommend keep (a new verb at the gold act). Applied: kept.

## Wave 2 (29 Nov 2026)

Script: `tools/progression/generators/create-core/wave2.py` (idempotent; the first-pass generators sit beside it and
ran from a scratch folder with the content index). `check_holes.py --family create-core` is at zero;
`build.py --check --coverage create-core` reports 0 errors; `datapacks/tools/check_datapacks.py` OK.

Done:

- **materials:** the 12 Create Metallurgy recipes in `create:` disabled (wolframite crushing, five `milling/crushed_raw_*`,
  graphite pressing, five `splashing/dirty_*_dust`). `create:crushing/tuff`, `tuff_recycling`, `ochrum` and
  `ochrum_recycling` restored to Create's own JSON, which also answers create-power (no electrum, no reggarfonite).
- **create-power:** `create:rolling/bamboo` and `create:rolling/paper` (Crafts & Additions' straw) disabled.
- **vanilla:** `create:potion_of_luck1` (LTAB) disabled; `create:crushing/emerald_ore` and `deepslate_emerald_ore`
  disabled (emeralds and their ores are cut for coins).
- **R2:** trains at Act 5. `create:item_application/railway_casing` is brass casing + `#c:ingots/cobalt`;
  `create:sequenced_assembly/track` deploys a `#c:nuggets/cobalt` then an iron or zinc nugget. Rows for the casing,
  track, station, signal, observer, controls, bogeys, railway-encased parts, train doors and Encased/Mixed railway
  casings are Act 5, Engineering 30. Schedules stay Act 4 (obsidian sheet and paper; harmless without a train).
- **R6:** `create:copycat_panel` and `create:copycat_step` hidden (replaced_by `framedblocks:framed_panel` and
  `framedblocks:framed_slab_edge`); Create's zinc stonecutting for both removed.
- **R7:** experience nugget and block replaced_by `create_enchantment_industry:experience` (Liquid Resonance). The
  Things and Misc experience sheet row is now `cut` (its recipe was already removed).
- **storage (AE2 compat):** checked. Create's five `create:*/compat/ae2/*` recipes mill certus, fluix, sky stone and ender
  pearls into AE2 dusts and mix fluix from charged certus; every input is already an AE2 material (Act 7), so none
  opens certus early. Kept.
- **Twilight Forest:** Petrolpark's drying rack (`petrolpark:shared/crafting/drying_rack`) and its one drying recipe
  disabled; row `cut`, replaced_by `twilightforest:oak_drying_rack`. Petrolpark has no config key for the feature;
  it is enabled by dependents, so the recipe is the lever.
- **food (Dragons Plus):** dye-fluid contact and open-pipe colouring off (`pack/config/create_dragons_plus-server.toml`);
  bulk ending (cobblestone to end stone) is already Act 8 by its input, dragon's breath, since dripstone duplication
  is off. The four Dragons Plus freezing duplicates were removed in the first pass; DnDesires' own are its family's.
- **Hole:** `create_things_and_misc:ticket_craft` used the cut shears; it now deploys with any `#c:tools/shear`
  (the Tinkers kama), keeping the tool.
- **vehicles' question (blaze balloon):** Things and Misc's Blaze Ballon is a white sail on a blaze burner that floats a
  "Balloon Blaze" entity, with a cannon that fires them. Neither index references the other mod (Aeronautics heats
  envelopes only from its own Hot Air Burner, fuelled by `#aeronautics:burner_fire`), so it does not heat an envelope.
  It is still a second, toy flight verb beside Aeronautics', and its Act 4 row was wrong (the burner is now Act 1).
  Outcome: cut both items and their recipes, replaced_by `aeronautics:adjustable_burner`. Unverified in game (no jar
  here to read its code).

Declined or left:

- **decor (wrench on framed blocks):** not testable without a game client; `framedblocks:framed_wrench` is decor's call.
- **Stonecutter vs masonry table:** R8 gives it to Core's masonry table (#20) via a hook row; not create-core's.

New requests from wave 2:

- **create-power (Power Grid)** and **vehicles (Steam 'n' Rails):** `powergrid:deploying/ceiling_tile` and
  `railways:crafting/copycat_headstock_link_and_pin` name `create:copycat_panel`, now without a recipe (R6). Swap in
  `framedblocks:framed_panel` or disable them, or rule 9 breaks for those two items.
- **decor:** Copycats+ conversion recipes that make `create:copycat_panel` or `create:copycat_step`
  (`copycats:crafting/copycat_panel_from_half_panels`, `copycat_step_from_conversion`) should be off with its shapes.
- **materials:** `#c:ingots/cobalt` and `#c:nuggets/cobalt` hold Tinkers', ChemLib's and Creating Space's cobalt; unify
  them to Tinkers' at Act 5 so trains can't open early through another mod's cobalt.

New design call:

8. **The train material.** Options: cobalt (Act 5's Nether ore, already a Tinkers metal); netherite (5, but scarce for
   bulk track); the obsidian sheet with a higher skill only. Recommend cobalt: a real Act 5 trip, and a nugget per
   track keeps lines affordable. Applied: cobalt.

## Wave 3: consolidation (29 Nov 2026)

Script: `tools/progression/generators/create-core/wave3.py` (idempotent; run after `wave2.py`). It removes 421 recipes,
retargets 3 and folds 1. All three checks are clean, and `consolidate.py` was re-run; every line left in
`consolidate/create-core.md` is handled below.

Merges (26 rows):

- **Create: Mixed Casing into Create Encased.** Its 153 blocks repeat Encased's casing parts (encased shafts, cogwheels,
  pipes, gearboxes) in two-material looks, and cover four woods where Encased covers every wood. The whole mod is cut,
  its 331 recipes are off and `machine_xp/create_mixed_casing.json` is deleted. Its 9 blocks registered in `create:`
  (`copper_encased_*`, `railway_encased_*`, `andesite_` and `brass_encased_fluid_pipe`) and its 6 same-named gearboxes
  are `merge` rows onto `createcasing:` ids.
- **Gearboxes:** Create: Connected's brass and vertical brass gearboxes merge into Create Encased's
  (`features.brass_gearbox = false` in `pack/config/create_connected-common.toml`).
- **Cogwheels:** Gears n' Kinetics' andesite cogwheel merges into Encased's, and its shaftless andesite cogwheel into
  its own shaftless cogwheel. Petrol's shaftless and large shaftless cogwheels merge into Gears n' Kinetics' (the full
  shaftless set). Petrol's differential and coaxial-cogwheel recipes now take those.
- **Petrol's brass depot** merges into Encased's (which has a depot per casing).
- **Sheets:** Encased's zinc sheet (into `chemlib:zinc_plate`) and andesite sheet (into `createdeco:andesite_sheet`),
  following Almost Unified's priority.
- **Track buffer:** Things and Misc's train stop merges into `railways:buffer` (vehicles asked for this).

Cuts:

- **Extended Wrenches:** the whole mod. It is a second wrench (cosmetic parts, augments and 70 swap recipes), and
  Create's wrench is the one.
- **Things and Misc second routes:** crushed magma (a second magma-cream route) and glue packaging (a second super-glue
  route).
- **storage's request:** `create:milling/compat/ae2/ender_pearl` is off, because ender dust is Garnished's crushed ender
  pearl.

Fold: Things and Misc's sprinkler head (copper ingot over dried kelp, used only by the sprinkler). The sprinkler now
takes copper ingots in its place.

Kept, each a different job:

- **Chains:**
  - The control chip is a sequenced assembly.
  - The rose quartz sheet is a press step.
  - Petrol's bevel cogwheel is a working block.
  - The vertical gearboxes and the linked transmitter are placement forms, the same pattern as Create's own vertical
    gearbox.
- **Look-alikes:**
  - Create's andesite, brass and copper doors slide and open for trains; the vanilla copper door swings.
  - `create:rope` is the rope pulley's block, not an item.
  - Oritech's steam engine makes FE; Create's makes rotation.
  - Dragons Plus's dyes and dragon's breath are fluids; vanilla's are items.
  - Both copycat bases are internal.
  - Music discs are collectibles.
  - The Things and Misc magnifying glass goes with the goggles (hook 2).

Requests to other families:

- **decor:**
  - Merge Create Deco's andesite, brass and copper bars, and its industrial iron window and pane, into Create's.
  - Check whether Create Deco's doors are swing doors (keep them) or repeat Create's sliding doors (merge them).
  - Merge Bits 'n' Bobs' industrial iron and weathered iron encased shafts and cogwheels into Create Encased's, the
    fuller family.
  - Keep one fluid hatch (Dragons Plus's; cut DnDesires').
  - Keep one cog crank and large cog crank (Gears n' Kinetics'; cut DnDesires').
  - Check `dndecor:belt` against Create's belt.
  - Chipped's pillar and small-brick copies of Create's palette blocks are hidden, with Create's as replaced_by.
- **quark:**
  - Hide Quark's andesite, calcite, diorite, granite, dripstone and tuff pillars, and its framed glass and pane, in
    favour of Create's fuller palette.
  - Cut `supplementaries:speedometer` if it is a second speed readout.
- **late-tech and decor:** `celestech:wrench` and `chiselsandbits:wrench` should merge into `create:wrench` unless each
  does a job Create's can't.
- **materials:** zinc and andesite sheets rely on Almost Unified (ChemLib and Create Deco). Say so if the canonical
  plate should be Create's instead.

Design call 9: **Create: Mixed Casing goes.** Options were to keep it as decor or cut it. I recommend cutting it,
because the same jobs are done by Encased's full wood set, and its two-material looks do not justify 153 blocks without
logical completion. Applied: cut.
- Integration (wave 3, materials' request): Create's chromatic compound, refined radiance, shadow steel and their casings (including Create Casing's) are kept as the survivors, made by Chromatic Return's mixer recipes. Carry this into the create-core generator.

## Wave 3b: frameworks (29 Nov 2026)

Script: `tools/progression/generators/create-core/wave3b.py` (idempotent; run after `wave3.py`).

- **One fan dyer.** Dragons Plus `enableBulkColoring = false` (`pack/config/create_dragons_plus-server.toml`).
  `mechanic:fan_coloring` is cut, replaced_by Garnished's dye blowing through the same Dragons Plus dye fluid.
- **Create: Connected's 32 dyeing catalysts are cut,** with every recipe that makes or uses them. A dye fluid source in
  front of the fan does the job. `mechanic:fan_catalysts` is corrected to match.
- **Non-vanilla dye fluids hidden:** Dragons Plus's dye_depot, dyenamics and bleached buckets and fluids (36 colours)
  and their mixing recipes, replaced_by the 16 vanilla dye fluids.
- **Slime:** Things and Misc's slime bucket merges into `tconstruct:earth_slime_bucket`, and its slime fluid into
  `#c:slime`. The mixer makes `tconstruct:earth_slime` from `#c:slime_balls`, the slime cake takes `#c:slime`, and the
  bucket-emptying recipe is off.
- **Fragile tanks are kept,** each with a different job. Both need the Simulated mod and carry the `sable:fragile`
  tag: they are ship tanks that shatter on impact, and the levitite one floats. They are not a carried canister.
  Not checked in game.
- **Fan dyeing and washing (16 colours each):**
  - Garnished dye-blowing recipes, in `create:dye_blowing/<colour>/...`, for Create's valve handles, postboxes and dyed
    table cloths.
  - The same for Tinkers' clear stained glass and panes (gear declined them as Create recipes).
  - Washing gives back the plain form: copper valve handle, white postbox, white table cloth, clear glass.
  - Toolboxes keep `create:toolbox_dyeing`, which keeps their contents.
- **Hook: sail and nixie dyeing.** What: Create's sails and nixie tubes are dyed by using a dye on the placed block.
  Why: the colour framework allows no in-world painting, and no dyed items exist to give them a fan recipe. Where: an
  Exile Core hook on Create's dye interaction, or a ruling that keeps it (row `mechanic:sail_nixie_world_dyeing`).
  Done when using a dye on a placed sail or nixie tube does nothing, or the ruling is recorded.
- **Checks:**
  - `build.py` and `check_datapacks.py` are clean; `check_merges.py` shows no create-core problems.
  - `check_holes.py` reports 2 false positives. `#c:slime` is a fluid tag (Tinkers' `c:fluid/slime`), and
    `tconstruct:earth_slime` is a fluid; the checker reads both as items.
- **Loose ends (2026-12-01, #1403).** `createcasing:industrial_iron_sheet` merges into `tfmg:cast_iron_sheet`
  (`#c:plates/industrial_iron` is substituted into `#c:plates/cast_iron`; Almost Unified's log hides it), and its press
  recipe from Create's industrial iron block is removed: the block is stonecut two from one iron ingot, so the press
  made cast iron sheet with no casting. Create Deco still unpacks that block into nine industrial iron (cast iron)
  ingots; that recipe is the decor family's.
