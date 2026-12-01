# Frameworks: fluids, gases, painting and dyeing (16th auditor)

Two cross-cutting rules from Ian, 29 Nov 2026:

- "liquids, gasses, etc., should all use similar frameworks"
- "if you're going to support painting, it should be supported by every mod consistently"

This family owns no mod. It owns the rules, `docs/progression/ledger/frameworks.csv` (36 rows: `mechanic:` and
`fluid:c:<substance>` rows that no other family uses, plus `ftblibrary:fluid_container`, which nobody owned), and the
`c:` fluid tags in `datapacks/exile-progression/data/c/tags/fluid/`. Every change to an id another family owns is in
"Requests to families" below. Generator: `tools/progression/generators/frameworks/ledger.py` writes the CSV.

## What was checked

- Every fluid in the content index: fluid tags (`<ns>:fluid/*`), `*_bucket` items, and every `fluid` entry in every
  recipe (index plus this data pack's overrides). About 520 fluids in 31 mods; 300 fluid tags.
- Every fluid-handling block: tanks, pipes, pumps, valves, hatches, drains, spouts, faucets, hoses, basins, canisters,
  gas tanks and gas pipes (about 280 ids), with each one's current verdict as `build.py` resolves it (later rows win).
- Every painting, dyeing and recolouring mechanic: recipe types, items, configs (Dragons Plus, Garnished, Create
  Connected, Amendments, Supplementaries, Quark, AE2, Oritech, Tom's, FramedBlocks, Copycats, Chipped, Create Framed).
- Every 16-colour set in the pack (ids that exist in at least 15 of the 16 vanilla colours and are not cut): 273 sets.
- Almost Unified's table (`pack/config/almostunified/`): it unifies items, not fluids, so fluids are unified here by
  `c:` tags plus a merge row for the losing bucket.

## Fluids: the framework

**Create carries, stores and pours every fluid from Act 0 to Act 6.** The basin and spout at Act 0; pipes (plain,
encased, glass, smart), pumps, tanks, valves, item drains, the hose pulley and the portable fluid interface at Act 1.
One unit: mB (1 bucket = 1,000 mB, a bottle 250 mB, an ingot 90 mB, a nugget 10 mB). One portable can: Diesel
Generators' canister. Recipes that take a fluid two mods make name `#c:<substance>`.

Later tiers keep the same network and add a verb:

| Act | Addition | Verb |
| --- | --- | --- |
| 1 | Tinkers' smeltery parts (seared drains, faucets, channels, tanks) | Melting and casting; Create pipes connect at the drains |
| 3 | Crafts and Additions' electric pump | A pump run on FE instead of rotation |
| 7 | AE2 fluid cells and portable fluid cell | Remote, networked fluid storage |
| 7 | Oritech machine fluid addon; Oritech pump on oil springs (R1) | Fluid ports on Oritech multiblocks; the finite oil wells |
| 8-9 | CelesTech machines | Use Create pipes; CelesTech's own pipes and tanks go when the fork is ready (late-tech hook 6) |

No mod keeps a parallel network. Already cut by their families before this pass, and confirmed: TFMG's 35 pipes,
pumps, valves and tanks; Oritech's fluid, framed and duct pipes; AE2's sky stone tank and fluid P2P; FramedBlocks'
tank; Diesel's oil barrel and 16 concrete-encased pipes; Create Stats' and Power Grid's pumps; Light Bulb's valves,
air pump and hoses; Create Metallurgy's faucet and basins; Supplementaries' faucet; CelesTech's water pump; Creating
Space's cryogenic tank; Create Stuff Additions' tanks; Mixed Casing's encased pipes (Create Encased does the same).

### Duplicate fluids (47 substances made by two or more mods)

The 36 Dye Depot, Dyenamics and Arts and Crafts dye fluids are not counted (colours beyond the 16, below).

| Substance | Mods | Canonical | Status |
| --- | --- | --- | --- |
| Molten metals (copper, iron, tin, zinc, brass, bronze, gold, silver, lead, electrum, steel, netherite, nickel, aluminum, constantan, invar, osmium, tungsten: 18) | Tinkers, Create Metallurgy, TFMG, Big Cannons | `tconstruct:molten_*` | Done (gear, materials, vehicles); `c:molten_*` tags complete |
| Slag | Create Metallurgy, TFMG | none (both cut) | Done |
| Molten cast iron | Big Cannons, Tinkers (pig iron) | `createbigcannons:molten_cast_iron` | Request gear (rename pig iron) |
| Crude oil, diesel, gasoline, heavy oil, naphtha | Oritech, Diesel, TFMG | Oritech's (R1) | Done; tag fix below |
| Ethanol | Diesel, ChemLib, Mad Lab | `createdieselgenerators:ethanol` | Done (materials merged ChemLib's) |
| Plant oil | Diesel, Garnished (peanut), Petrolpark (sunflower), Crafts and Additions (seed) | `createdieselgenerators:plant_oil` | Request food (peanut oil) |
| Sulfuric acid | ChemLib, Oritech, TFMG, Mad Lab | `chemlib:sulfuric_acid` | Hooked (late-tech hook 13) |
| Hydrogen, oxygen, helium, nitrogen, argon | ChemLib, CelesTech, TFMG, Broken Bad, Creating Space | ChemLib's | Request late-tech (fork) and materials (argon) |
| Chlorine, ammonia, hydrochloric acid, CO2, ethylene, butane, propane, neon, methane, SO3 | ChemLib, TFMG, Mad Lab, Broken Bad, Creating Space | ChemLib's | Done (others cut) |
| Honey | Create, Tinkers | `create:honey` | Done (gear merged Tinkers') |
| Potion | Create, Tinkers | `create:potion` | Request gear |
| Slime | Tinkers (earth slime), Things and Misc | `tconstruct:earth_slime` | Request create-core |
| Dragon's breath | Dragons Plus, Garnished | `create_dragons_plus:dragon_breath` | Done (food merged Garnished's) |
| Blood | Iron's Spells, Petrolpark | `irons_spellbooks:blood` | Done (Petrolpark hidden) |
| Caramel | Confectionery, Create Cafe | `create_confectionery:caramel` | Done (food) |
| Experience | Enchantment Industry, Sophisticated Core | Liquid Resonance (R10) | Done (magic, storage) |

38 resolved before this pass, 9 open (the requests). Look-alikes that are different substances stay: Create's
chocolate against Confectionery's dark, white and ruby; Create's builder's tea against Create Cafe's teas; CelesTech's
liquid (cryogenic) hydrogen, helium, oxygen and nitrogen against the gases (design call 2); TFMG's coloured liquid
concrete (materials' structural concrete); Garnished's mastic resins.

### Duplicate handlers (127 found)

103 already cut and 20 hooked (CelesTech's 19 pipes and tanks; Light Bulb's flare stack). Open: Oritech's portable
tank, Dragons Plus' two fragile tanks (verify), and TFMG's concrete hose (its cut row is overridden by a later glob in
materials' own file). Dndesires' fluid hatch was merged into Dragons Plus' by decor this wave.

### c: fluid tags written (data/c/tags/fluid/, replace:false, every entry required:false)

- Fixes: `crude_oil` += `oritech:still_oil` (the one crude oil was missing from its own tag); `heavy_oil` +=
  `oritech:still_heavy_oil`.
- ChemLib (canonical chemistry): `sulfuric_acid` (extended materials' file), `ethanol`, `hydrochloric_acid`, `ammonia`,
  `chlorine`, `mercury`, `carbon_dioxide`, `carbon_monoxide`, `sulfur_dioxide`, `ethylene`, `hydrogen`, `helium`,
  `oxygen`, `nitrogen`, `argon` (with CelesTech's hydrogen, helium, argon where it has them).
- CelesTech: `deuterium`, `liquid_hydrogen`, `liquid_helium`, `liquid_oxygen`, `liquid_nitrogen`.
- `gaseous` (NeoForge's own convention tag): every ChemLib and CelesTech gas; Oritech's steam was already in it.
- Food and craft: `potion` += `create:potion`; `slime` += `create_things_and_misc:slime`; `plantoil` +=
  `#garnished:peanut_oil`.
- Molten: `molten_amethyst`, `clay`, `glass`, `obsidian`, `quartz`, `diamond`, `debris`, `slimesteel`, `queens_slime`,
  `cinderslime`, `knightmetal`, `steeleaf`, `porcelain` (each `#tconstruct:molten_<x>`); `molten_adamant`, `biosteel`,
  `duratium`, `energite` (Oritech's `still_molten_*`).

Gotcha: `#c:oil` holds Petrolpark's sunflower cooking oil as well as Oritech's crude, and Oritech's refinery reads
`#c:oil`. Name `#c:crude_oil` for crude (request to late-tech). Tags cannot remove an entry without `replace:true`.

## Gases

No mod in the roster has a separate gas system. CelesTech's recipes take gases as ordinary fluid stacks
(`"fluid": "celestech:hydrogen"`); ChemLib registers every gas as a fluid with a bucket; Oritech's steam is a fluid;
TFMG and Creating Space (both cut) did the same. Mekanism, the one mod with a chemical registry, is not in the pack.
So **a gas is a fluid**: it moves in Create pipes, sits in Create tanks, is tagged `#c:gaseous` and `#c:<gas>`, and
ChemLib's fluid is canonical for every element and compound. CelesTech's gas pipes and gas tanks are cut by its fork
(late-tech hook 6, extended below). Exile Core can read `#c:gaseous` for hazards (venting, the flare stack's CO2).

## Painting and dyeing

What the pack had:

| Mechanic | Mod | Covers | Verdict |
| --- | --- | --- | --- |
| Dye + item in the grid | vanilla and every mod | each mod's own sets | Kept: the base of every colour |
| Dyed water in a cauldron | Amendments | anything with a grid dye recipe | Kept (quark family): hand batches |
| Dyeable items (leather, backpacks, toolboxes, wrenches, engines, presents, Tinkers' dyed modifier) | many | `#minecraft:dyeable` and per-mod recipes | Kept: same rule (grid) |
| Fan through dye fluid | Garnished dye blowing (37 sets) | recipe per set | **Kept: the one bulk dyer** |
| Fan through dye fluid | Dragons Plus bulk colouring | code | Off (request create-core) |
| Fan dyeing catalyst blocks | Create Connected (32) | Garnished's fan | Cut (request): the dye fluid itself is the catalyst |
| Mastic resin as a dye catalyst | Garnished | Garnished's fan | Dropped from the catalyst tags (request food) |
| Dye fluid colours what touches it | Dragons Plus | items and mobs | Off (create-core, done) |
| Right-click a placed block with dye | Amendments `dye_blocks` | Moonlight colour sets | Off (default) |
| Soap cleans placed blocks | Supplementaries | Moonlight colour sets | Off (request quark); soap's grid recipe stays |
| Machine paints | Oritech (9) | Oritech machines only | Cut (request late-tech) |
| Paint kit, painted trim | Tom's Simple Storage | its own trims | Hidden already (storage) |
| Colour applicator, paint balls | AE2 | ME cables | Kept: functional (splits channels), not decor |
| Camo (copy a block's look) | FramedBlocks (Copycats cut) | every block | Kept: look-copying, not colouring; camo with a dyed block gives a dyed framed shape |
| Colours beyond the 16 | Dragons Plus, Create Connected, Garnished, Create Framed | no dye exists for them | Hidden (requests) |

**Decision: one colour framework, crafted variants at three scales.** The only colours are the 16 vanilla dyes, and
every colour is a crafted dyed variant. A player makes it by hand in the grid (or at its station), in a batch in a
cauldron of dyed water, or in bulk with an encased fan blowing through Dragons Plus dye fluid (Garnished's
`dye_blowing` recipe type, catalyst `#c:dyes/<colour>`). Soap clears colour by hand; Create's fan splashing clears it in
bulk. In-world painting of placed blocks is off everywhere, because each system covered only some blocks. Why this
one: it is the only option that covers every mod today, since the cauldron reads each mod's own grid recipes and the
fan works from data (recipes and tags), so EMI shows every route.

**Paint comes back only for every block (2026-12-01).** Ian asked to extend the dyes to paint. Exile Core's paint
([docs/dyes.md](../../dyes.md) § Paint) tints any placed block of any mod in one of the same 16 colours, plus the Glow
and Ghost coats, and soap clears it. It is the one in-world colour; every system above stays off. It is built only
once the coverage spike ([#1554](https://github.com/cybersicilian/exilecraft/issues/1554)) shows the tint reaches
every way a block is drawn, so this section's rule holds. Crafted dyed variants are unchanged: paint covers what has
no dyed form.

Consistency means every 16-colour set gets all three. The grid and the cauldron already work for every set with a
dye recipe. The fan covers 37 of 273 sets, so each family adds `dye_blowing` recipes (one per colour, input any colour
of the set, `"type": "garnished:<colour>_dye_blowing"`, file under its own namespace, e.g.
`data/create/recipe/dye_blowing/<colour>/valve_handle.json`) and a `create:splashing` recipe back to the base. Chipped
variants and stonecut or chiselled forms take their colour from the dyed base block and need no recipe.

**Exempt routes (#955).** Three colour routes sit outside the three scales, each settled in the ledger:
- `mechanic:dye_in_place`: Create's sails and nixie tubes and Bits 'n' Bobs' nixies are dyed on the placed block. Their
  colours have no item, so there is nothing to craft; the mod's own right-click stays, for those blocks only.
- `mechanic:loom_dye_route`: the loom puts a pattern on a banner. It is a pattern, not a recolour; the banner's colour
  is its wool's.
- `mechanic:cooking_dye_route`: food that takes a dye (Garnished's coloured mastic resins, Farm & Charm's biscuit)
  consumes it as an ingredient at its station.

## Requests to families

**create-core** (create, create_connected, create_dragons_plus, create_things_and_misc)
1. `pack/config/create_dragons_plus-server.toml`: `[recipes] enableBulkColoring = false`. Garnished's dye
   blowing already takes Dragons Plus dye fluid (`#c:dyes/<colour>`) as its catalyst. Row
   `mechanic:fan_coloring` becomes `cut`, replaced_by `mechanic:garnished_dye_blowing`.
2. Cut `create_connected:*_fan_dyeing_catalyst` (16 vanilla colours plus 16 `dye_depot_*`) and the recipes
   `create_connected:filling/*_fan_dyeing_catalyst_dragons_plus` and `*_fan_dyeing_catalyst_garnished`; replaced_by
   "a Dragons Plus dye fluid source in front of the fan". Fix the dye part of `mechanic:fan_catalysts`.
3. Hide `create_dragons_plus:dye_depot_*`, `create_dragons_plus:dyenamics_*` and
   `create_dragons_plus:arts_and_crafts_bleached_*` (buckets and fluid blocks), replaced_by the 16 vanilla colours.
   Today `create_dragons_plus:*` keeps them.
4. `create_things_and_misc:slime_bucket`: `merge`, replaced_by `tconstruct:earth_slime_bucket`. Its recipes take
   `#c:slime` and make `tconstruct:earth_slime`.
5. `create_dragons_plus:fragile_fluid_tank` and `levitite_fragile_fluid_tank`: check in game what they do. If a fragile
   tank is a carried tank, merge it into `createdieselgenerators:canister`. If it is the ship or contraption tank
   that shatters (Aeronautics), keep it and write that verb in the row.
6. Fan dyeing and splashing recipes for `create:*_valve_handle`, `*_table_cloth` (dyed), `*_sail`, `*_nixie_tube` and
   `*_postbox`. Toolboxes keep the grid recipe `create:toolbox_dyeing`, which keeps their contents.

**create-power**
1. Check that Diesel's `fuel_type/ethanol` and `fuel_type/plantoil` read the `#c:ethanol` and `#c:plantoil` fluid
   tags, so the merged fluids burn the same. If they name ids, point them at the tags.

**materials** (chemlib, tfmg and the others)
1. `tfmg:concrete_hose`: its `cut` row sits above the glob `tfmg:*concrete*` (`keep`), which overrides it. Move the
   row below the glob.
2. `chemlib:argon_bucket`: offer it at Act 8 (CelesTech uses argon), or tell frameworks to drop `chemlib:argon` from
   `c:argon` and `c:gaseous`.
3. Confirm ChemLib's fluid ids. My tag files use `chemlib:<name>` for the source fluid (you used
   `chemlib:sulfuric_acid_flowing` for the flowing one). If ChemLib names them differently, correct the entries in
   `data/c/tags/fluid/` (every entry is `required:false`, so a wrong id fails silently).
4. Fan dyeing and splashing for TFMG's colour sets: `tfmg:*_concrete` (and `_slab`, `_stairs`, `_wall`),
   `*_rebar_concrete*` and `*_caution_block`.

**late-tech** (oritech, celestech, rocketnautics)
1. `oritech:small_tank_block` (Portable Tank): `cut`, replaced_by `create:fluid_tank` (placed) and
   `createdieselgenerators:canister` (carried). Disable `oritech:crafting/stank`. `oritech:crafting/refinerymodule`
   and `refinerymodulealt` take `create:fluid_tank` in its place.
2. Oritech's machine paints (`oritech:camo_paint`, `diamond_paint`, `fluxite_paint`, `industrial_paint`,
   `netherite_paint`, `orange_paint`, `redstone_paint`, `sculk_paint`, `white_paint`): `cut`, replaced_by
   `mechanic:dye_framework`. Disable `oritech:crafting/_camopaint`, `_diamondpaint`, `_fluxitepaint`,
   `_industrialpaint`, `_netheritepaint`, `_orangepaint`, `_redstonepaint`, `_sculkpaint` and `_whitepaint`. The
   overrides in the data pack for `_camopaint` and `_fluxitepaint` become disables.
3. `oritech:refinery/oilbase` and `oritech:refinery/oilalt`: `fluidInput` from `#c:oil` to `#c:crude_oil`, because
   `#c:oil` holds Petrolpark's sunflower oil.
4. Hook 13 (sulfuric acid): when materials confirms ChemLib's fluid id, the refinery outputs
   (`refinery/heavyoil`, `oilbase`, `oilalt`, `lava`, `lavaalt`) make ChemLib's acid.
5. Hook 6 (CelesTech plumbing): add that its machine recipes (`fluidos_entrada` and `fluidos_salida`) accept
   `#c:hydrogen`, `#c:helium` and `#c:argon` and make ChemLib's gases, so `celestech:hydrogen` and `celestech:helium`
   merge into ChemLib's. The cryogenic `liquid_*`, `nebula_gas`, `enriched_gas` and `deuterium` stay CelesTech's.
6. `rocketnautics:fluid_hose` and `hose_anchor`: keep them only if they move fluid into Create tanks through the
   standard fluid capability (the refuelling verb), and record that in the row.

**decor**
1. Fan dyeing and splashing for `handcrafted:*_cushion` and `*_sheet`; `interiors:*_chair`, `*_cushion` and
   `*_floor_chair`; `createdeco:*_placard` and `*_shipping_container`; Design n Decor's 16 sets (`dndecor:*_container`,
   `solid_*_container`, `*_cogwheel`, `*_large_cogwheel`, `*_industrial_cogwheel`, `*_large_industrial_cogwheel`,
   `*_flywheel`, `*_large_fan`, `*_dark_metal_block`, `*_dark_metal_plating`, `*_display_board`,
   `*_large_metal_girder`, `*_sheet_metal`, `*_small_deepslate_tiles`, `*_stone_metal`, `*_velvet_block`);
   `dndesires:*_asphalt`; `bits_n_bobs:*_large_nixie_tube` and `*_nixie_board`; `createframed:*_package`. Chipped
   needs none.
2. No change to FramedBlocks: its camo is the one way to give a block another block's look.

**food** (garnished, farmersdelight)
1. `garnished:peanut_oil_bucket`: `merge`, replaced_by `createdieselgenerators:plant_oil_bucket`. Garnished's
   recipes that make peanut oil make `createdieselgenerators:plant_oil`; recipes that use it take `#c:plantoil`.
   I added `#garnished:peanut_oil` to `#c:plantoil`.
2. `data/garnished/tags/fluid/fan_processing_catalysts/dye/<colour>.json` (16 files): `replace:true` with the single
   value `#c:dyes/<colour>` (drops mastic resin as a second dye fluid).
   `data/garnished/tags/block/fan_processing_catalysts/dye/<colour>.json`: `replace:true`, empty (drops Create
   Connected's catalyst blocks).
3. Fan dyeing for the base `garnished:*_zultanite` (its cut and polished forms follow by stonecutting). Note on
   `mechanic:garnished_dye_blowing` that it is the one bulk dyer for every set.

**gear** (tconstruct)
1. `tconstruct:potion_bucket`: `merge` into `create:potion` (alchemy mixes potions in Create basins), if Tinkers'
   potion casting accepts `#c:potion`. Its recipes then take `#c:potion`. If casting needs its own fluid, keep it and
   record why.
2. When Tinkers' pig iron is renamed cast iron (your hook), frameworks adds `tconstruct:molten_pig_iron` to
   `c:molten_cast_iron` and Big Cannons' fluid merges into it.
3. Fan dyeing and splashing for `tconstruct:*_clear_stained_glass` and `*_clear_stained_glass_pane`.

**quark** (quark, supplementaries, amendments)
1. `pack/config/supplementaries-common.toml`: `[functional.soap] block_cleaning_enabled = false`, so soap clears colour
   in the grid only, the same as the rest of the framework.
2. `pack/config/amendments-common.toml`: write `[misc] dye_blocks = false` explicitly, with a comment pointing here.
   It is already the default.
3. Fan dyeing and splashing for `supplementaries:awning_*`, `bunting_*`, `candle_holder_*`, `flag_*` and `present_*`.

**vehicles**
1. Fan dyeing and splashing for Steam 'n' Rails' 16 locometal sets (`railways:*_locometal*`, the boilers and
   `*_conductor_cap`), `aeronautics:*_envelope`, and
   `simulated:*_handle`, `*_nameplate` and `*_symmetric_sail`. Simulated's portable engine keeps its grid recipe.

**storage, magic, nature, bosses, twilight, vanilla**: no change. (AE2's colour applicator stays as the functional cable
colour. Twilight's ominous candles follow the candles.)

## Design calls

1. **An in-world paint brush?** Options: (a) no in-world painting, with crafted variants at three scales; (b) turn on
   Amendments' `dye_blocks` and Supplementaries' soap cleaning, so a player right-clicks any placed block of a
   16-colour set with dye or soap (Moonlight's colour sets should find every mod's sets automatically, unverified);
   (c) an Exile Core brush driven by the family manifest. Recommend (a) now, and (c) if Ian wants painting as a verb.
   **Default applied: (a).**
2. **Cryogenic liquids.** CelesTech's liquid hydrogen, helium, oxygen and nitrogen are a second state of ChemLib's
   gases. Keep them as separate fluids, since liquefying is the condenser's verb, or merge them into the gases.
   **Default: keep** (`c:liquid_*` tags).
3. **Two ways to drain a source.** The hose pulley (Act 1) and Oritech's pump (Act 7) both drain fluid from the world.
   **Default: keep both under R1.** Oritech's pump is the oil-well pump and the hose pulley does everything else. The
   alternative is to cut Oritech's pump and let the hose pulley drain oil springs.

## Hooks

1. **Fluid units on every surface** (#35, already filed). What: the UI kit shows mB on tanks, gauges and tooltips. Why:
   one unit. Where: Exile Core UI kit. Done when no mod's own unit reaches the player.
2. **Gases vent** (with pollution, #16). What: a broken tank or open pipe end holding a `#c:gaseous` fluid releases it
   into the region's air, and the flare stack adds CO2. Why: gases behave as gases inside the one fluid framework.
   Where: Exile Core hazards and pollution. Done when venting a gas changes the region's air and the flare stack row
   resolves.

## Unverified

- ChemLib's and CelesTech's fluid ids (taken from block ids and recipes; flowing ids guessed). Every tag entry is
  `required:false`.
- Whether Dragons Plus' bulk colouring is separate code from Garnished's dye blowing, and whether Garnished's fan still
  dyes through Dragons Plus fluid with it off. Test in game.
- What Dragons Plus' fragile tanks do; whether Moonlight's colour sets cover every mod (design call 1b only).
- Whether Diesel's fuel types and Tinkers' potion casting read tags.
- Integration ruling (wave 3b): sulfuric acid is Oritech's, as materials merged it, and ChemLib's merges into it. This overrides the table above; late-tech followed it.
