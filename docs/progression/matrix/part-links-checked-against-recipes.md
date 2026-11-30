# The compatibility matrix: Part links checked against recipes

_A part of [matrix.md](../matrix.md), split there to stay under the size limit._

## Part links checked against recipes

| | Consumer | Supplier | What | Recipes |
| --- | --- | --- | --- | --- |
| MISSING | `autumnity:pumpkins` | `minecraft:redstone` | a redstone torch (Act 1) | no recipe of the consumer takes a part of the supplier |
| MISSING | `complicated_bees:apiary` | `chemlib:elements` | silver (stand-in for the Royal Comb) | no recipe of the consumer takes a part of the supplier |
| MISSING | `irons_spellbooks:scribing` | `chemlib:elements` | silver in uncommon ink | no recipe of the consumer takes a part of the supplier |
| MISSING | `irons_spellbooks:spells` | `chemlib:elements` | silver in the Ironbound Tome (the Field tome stand-in); cobalt and platinum rebind the Grimoire and Codex | no recipe of the consumer takes a part of the supplier |
| MISSING | `irons_spellbooks:wards` | `chemlib:elements` | silver in the five crafted ward rings | no recipe of the consumer takes a part of the supplier |
| OK | `ae2:certus` | `oritech:machines` | the charger charges by induction through an Oritech coil (weave) | `ae2:network/blocks/crystal_processing_charger` (Act 7 into Act 7) |
| OK | `ae2:network` | `create:processing` | the inscriber is a Create mechanical press (weave) | `ae2:network/blocks/inscribers` (Act 1 into Act 7) |
| OK | `ae2:network` | `createaddition:power` | the energy acceptor buffers in a Crafts & Additions capacitor (weave) | `ae2:network/blocks/energy_energy_acceptor` (Act 3 into Act 7) |
| OK | `ae2:network` | `extendedae:addons` | ExtendedAE's quartz blend is the one silicon recipe | `extendedae:blasting/quartz_blend` (Act 7 into Act 7) |
| OK | `ae2:spatial` | `celestech:stellar` | the quantum ring entangles through a CelesTech quantum circuit (weave, #759) | `ae2:network/blocks/quantum_ring` (Act 9 into Act 9) |
| OK | `ae2:spatial` | `oritech:atomic` | prometheum in the quantum ring, spatial IO port and wireless receiver | `ae2:network/blocks/quantum_ring` (Act 9 into Act 9) |
| OK | `ae2wtlib:wireless` | `ae2:network` | terminals, energy cells and processors | 10 recipes, e.g. `ae2:advanced_card`, `ae2:annihilation_plane`, `ae2:energy_cell` |
| OK | `ae2wtlib:wireless` | `ae2:spatial` | the wireless receiver; the quantum ring for the bridge card | `ae2wtlib:pattern_access/wireless_pattern_access_terminal` (Act 9 into Act 9) |
| OK | `aeronautics:airships` | `create:processing` | crushing and mixing the blend | 19 recipes, e.g. `#c:plates/brass`, `create:andesite_alloy`, `create:brass_casing` |
| OK | `aeronautics:propellers` | `create:kinetics` | Create's propeller and shafts | `aeronautics:andesite_propeller` (Act 1 into Act 3) |
| OK | `aeronautics:smart_propellers` | `simulated:autopilot` | the gyroscopic mechanism | `aeronautics:gyroscopic_propeller_bearing` (Act 5 into Act 5) |
| OK | `alloyed:alloys` | `chemlib:elements` | tin for bronze | `alloyed:mixing/bronze_ingot` (Act 1 into Act 3) |
| OK | `apotheosis:affixes` | `tconstruct:tools` | the salvaging table takes a Tinkers pick head and small axe head | 4 recipes, e.g. `tconstruct:kama`, `tconstruct:pick_head`, `tconstruct:small_axe_head` |
| OK | `apotheosis:gems` | `tconstruct:tools` | the gem cutting table takes a kama (was shears) | 4 recipes, e.g. `tconstruct:kama`, `tconstruct:pick_head`, `tconstruct:small_axe_head` |
| OK | `ars_nouveau:glyphs` | `create:contraptions` | glyphs are built from Create parts: mechanical piston (Gust), deployer (Place Block), funnel (Toss), content observer (item detector) | `ars_nouveau:glyph_place_block` (Act 1 into Act 3) |
| OK | `bellsandwhistles:train_dressing` | `create:processing` | brass and andesite alloy | 56 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/brass`, `create:andesite_alloy` |
| OK | `botania:mana` | `create:contraptions` | the spreader turntable turns on a sticky mechanical piston | `botania:spreader_turntable` (Act 1 into Act 3) |
| OK | `brewinandchewin:keg` | `farmersdelight:crops` | crops and mushrooms as ingredients | 22 recipes, e.g. `#c:foods/cabbage`, `#c:foods/onion`, `#c:foods/pasta` |
| OK | `celestech:implants` | `chemlib:elements` | iridium plates in the upper implant tables | `celestech:mesa/mesa_implantes_4` (Act 9 into Act 9) |
| OK | `celestech:refining` | `create:kinetics` | a mechanical piston in the rolling mill and the resonant pulverizer | `celestech:mesa/compresor` (Act 0 into Act 8) |
| OK | `celestech:refining` | `rocketnautics:titanium_ore` | raw titanium crushes to ilmenite dust (weave) | `celestech:crushing/raw_titanium` (Act 8 into Act 8) |
| OK | `celestech:space` | `ae2:network` | and is driven by an AE2 engineering processor (weave) | `celestech:mesa/ensamblador_fabricador` (Act 7 into Act 8) |
| OK | `celestech:space` | `oritech:machines` | the structure assembler runs on an Oritech motor (weave) | `celestech:mesa/ensamblador_fabricador` (Act 7 into Act 8) |
| OK | `cgs:heavy_guns` | `create:processing` | precision mechanisms and pressed sheets | 25 recipes, e.g. `#c:plates/brass`, `#create:toolboxes`, `create:andesite_alloy` |
| OK | `complicated_bees:apiary` | `create:processing` | brass for the analyzer | 10 recipes, e.g. `#c:ingots/brass`, `#c:plates/brass` |
| OK | `complicated_bees:mellarium` | `alloyed:alloys` | bronze plates | 4 recipes, e.g. `#c:plates/bronze` |
| OK | `computercraft:colour` | `create:processing` | a precision mechanism | 26 recipes, e.g. `#c:plates/brass`, `create:electron_tube`, `create:precision_mechanism` |
| OK | `computercraft:computers` | `create:processing` | an electron tube for the logic | 26 recipes, e.g. `#c:plates/brass`, `create:electron_tube`, `create:precision_mechanism` |
| OK | `create:processing` | `tfmg:industry` | TFMG lead and nickel ores crushed into Create's crushed ores | `create:crushing/lead_ore` (Act 2 into Act 2) |
| OK | `create_confectionery:chocolate` | `create:processing` | bar of chocolate, wheat and cinder flour | 6 recipes, e.g. `create:bar_of_chocolate`, `create:cinder_flour`, `create:wheat_flour` |
| OK | `create_confectionery:chocolate` | `farmersdelight:kitchen` | hot cocoa | `create_confectionery:soothing_hot_chocolate_recipe` (Act 1 into Act 3) |
| OK | `create_connected:controls` | `create:processing` | electron tube and golden sheet in the control chip | `create_connected:sequenced_assembly/control_chip` (Act 1 into Act 2) |
| OK | `create_connected:kinetics` | `create:kinetics` | Create shafts, cogs and casing | 60 recipes, e.g. `create:andesite_casing`, `create:blaze_cake`, `create:brass_casing` |
| OK | `create_connected:storage` | `create:kinetics` | Create casing and parts | 60 recipes, e.g. `create:andesite_casing`, `create:blaze_cake`, `create:brass_casing` |
| OK | `create_enchantment_industry:enchanting` | `apotheosis:affixes` | Apotheosis materials and gem dust in the gem cutter, essences and affix templates | 10 recipes, e.g. `apotheosis:common_material`, `apotheosis:epic_material`, `apotheosis:gem_dust` |
| OK | `create_enchantment_industry:enchanting` | `apothic_enchanting:enchanting` | pearl endshelf, infused breath and ender lead | 7 recipes, e.g. `apothic_enchanting:ender_lead`, `apothic_enchanting:infused_breath`, `apothic_enchanting:pearl_endshelf` |
| OK | `create_enchantment_industry:enchanting` | `create:processing` | brass sheets, brass casing and andesite alloy in every machine | 21 recipes, e.g. `#c:ingots/brass`, `#c:plates/brass`, `create:andesite_alloy` |
| OK | `create_enchantment_industry:enchanting` | `create_dragons_plus:fan_types` | the blaze enchanter and forger take Dragons Plus' blaze upgrade template | `create_enchantment_industry:smithing/blaze_enchanter` (Act 4 into Act 4) |
| OK | `create_enchantment_industry:printer` | `create:processing` | brass sheet and a spout | 21 recipes, e.g. `#c:ingots/brass`, `#c:plates/brass`, `create:andesite_alloy` |
| OK | `create_hypertube:tubes` | `create:processing` | brass sheets and precision mechanisms | 16 recipes, e.g. `create:andesite_alloy`, `create:brass_hand`, `create:brass_sheet` |
| OK | `create_jetpack:jetpack` | `create:fluids` | a Create fluid tank | 2 recipes, e.g. `create:chute`, `create:fluid_tank`, `create:precision_mechanism` |
| OK | `create_jetpack:jetpack` | `create:kinetics` | a propeller and a shaft | 2 recipes, e.g. `create:chute`, `create:fluid_tank`, `create:precision_mechanism` |
| OK | `create_mechanical_extruder:extruder` | `create:kinetics` | an andesite casing and shaft (brass casing for the brass extruder) | `create_mechanical_extruder:crafting/mechanical_extruder` (Act 0 into Act 7) |
| OK | `create_mobile_packages:robo_bees` | `create:packages` | a packager in the mobile packager | `create_mobile_packages:mobile_packager` (Act 4 into Act 4) |
| OK | `create_mobile_packages:robo_bees` | `create:vaults` | an item vault in each robo bee | `create_mobile_packages:robo_bee` (Act 3 into Act 4) |
| OK | `create_pattern_schematics:patterns` | `create:processing` | an iron sheet in the empty pattern schematic | `create_pattern_schematics:pattern_schematic` (Act 1 into Act 1) |
| OK | `create_things_and_misc:access` | `create:processing` | a copper sheet in each card | `create_things_and_misc:card_craft` (Act 1 into Act 1) |
| OK | `create_things_and_misc:decor` | `create:kinetics` | andesite alloy in the wood sails | `create_things_and_misc:oak_sail_craft` (Act 0 into Act 0) |
| OK | `create_things_and_misc:sculk_gadgets` | `create:processing` | cogwheels in the vibration mechanism | `create_things_and_misc:vibration_mecanism_craft` (Act 0 into Act 6) |
| OK | `create_things_and_misc:sprinkler` | `create:fluids` | a fluid tank in the sprinkler | `create_things_and_misc:sprinkler_craft` (Act 1 into Act 1) |
| OK | `create_train_parts:train_parts` | `create:kinetics` | andesite, brass, copper and railway casings | 40 recipes, e.g. `create:andesite_casing`, `create:belt_connector`, `create:brass_casing` |
| OK | `createaddition:cakes` | `create:food` | Create dough in the cake base | `createaddition:compacting/cake_base` (Act 0 into Act 1) |
| OK | `createaddition:power` | `alloyed:alloys` | bronze plates in the alternator, motor and capacitor | 8 recipes, e.g. `#c:plates/bronze` |
| OK | `createaddition:power` | `create:kinetics` | andesite alloy in the alternator | `createaddition:mechanical_crafting/alternator` (Act 0 into Act 3) |
| OK | `createaddition:rolling` | `create:kinetics` | andesite alloy and a shaft in the rolling mill | `createaddition:crafting/rolling_mill` (Act 0 into Act 1) |
| OK | `createbigcannons:artillery` | `create:kinetics` | andesite casing, shafts and a blaze burner | 59 recipes, e.g. `#c:ingots/brass`, `#c:plates/brass`, `create:andesite_alloy` |
| OK | `createbigcannons:munitions` | `create:processing` | brass and the millstone's nitropowder | 59 recipes, e.g. `#c:ingots/brass`, `#c:plates/brass`, `create:andesite_alloy` |
| OK | `createcafe:drinks` | `create:processing` | wheat flour, milling, mixing | 7 recipes, e.g. `create:polished_cut_diorite_slab`, `create:polished_cut_limestone_slab`, `create:wheat_flour` |
| OK | `createcasing:encased` | `create:kinetics` | Create gearboxes, shafts and cogs | `createcasing:crafting/configurable_gearbox` (Act 0 into Act 1) |
| OK | `createcobblestone:generator` | `create:contraptions` | a mechanical drill in the generator | `createcobblestone:mechanical_generator` (Act 1 into Act 1) |
| OK | `createdeco:metal_decor` | `create:kinetics` | andesite alloy, brass and metal sheets | 156 recipes, e.g. `#c:ingots/andesite_alloy`, `#c:ingots/brass`, `#c:nuggets/brass` |
| OK | `createdeco:shipping_containers` | `create:logistics` | a Create item vault (Act 3) | 156 recipes, e.g. `#c:ingots/andesite_alloy`, `#c:ingots/brass`, `#c:nuggets/brass` |
| OK | `createdieselgenerators:asphalt` | `oritech:oil` | heavy oil from the refinery | `createdieselgenerators:crafting/asphalt_block` (Act 7 into Act 7) |
| OK | `createdieselgenerators:burner` | `create:burner` | an empty blaze burner in the liquid burner | `createdieselgenerators:crafting/burner` (Act 1 into Act 3) |
| OK | `createdieselgenerators:engines` | `create:fluids` | a Create fluid tank in the engine | `createdieselgenerators:crafting/diesel_engine` (Act 1 into Act 7) |
| OK | `createdieselgenerators:fuels` | `create:kinetics` | andesite alloy in the basin lid | `createdieselgenerators:crafting/basin_lid` (Act 0 into Act 1) |
| OK | `createdieselgenerators:fuels` | `garnished:nuts` | peanuts pressed into plant oil (a second input from Act 3; seeds give it at Act 1) | 1 recipes, e.g. `garnished:garnish_powder`, `garnished:peanut` |
| OK | `createframed:framed_glass_and_cardboard` | `create:processing` | Create's framed glass, cardboard and pulp | 263 recipes, e.g. `create:bound_cardboard_block`, `create:cardboard`, `create:cardboard_block` |
| OK | `creategbd:turrets` | `create:kinetics` | a shaft | 4 recipes, e.g. `create:shaft`, `create:zinc_nugget` |
| OK | `creategoggles:goggles` | `create:processing` | Create's goggles and brass sheets | 2 recipes, e.g. `#c:plates/brass`, `create:goggles` |
| OK | `createharmonics:jukebox` | `create:processing` | brass, electron tubes, a precision mechanism, polished rose quartz | 7 recipes, e.g. `#c:ingots/brass`, `create:andesite_alloy`, `create:electron_tube` |
| OK | `createhorsepower:horse_crank` | `create:kinetics` | a cogwheel in the crank | `createhorsepower:horse_crank` (Act 0 into Act 1) |
| OK | `createoreexcavation:veins` | `create:kinetics` | a mechanical drill and brass casing in the drilling machine | `createoreexcavation:drilling_machine` (Act 1 into Act 8) |
| OK | `createrailwaysnavigator:navigator` | `create:trains` | railway casing, display board, precision mechanism | 8 recipes, e.g. `#c:plates/obsidian`, `create:andesite_alloy`, `create:display_board` |
| OK | `delightfulcreators:kitchen` | `create:processing` | the mixer, spout and deployer recipes | 5 recipes, e.g. `create:andesite_casing`, `create:shaft`, `create:wheat_flour` |
| OK | `delightfulcreators:kitchen` | `farmersdelight:kitchen` | the dishes and intermediates it automates | 78 recipes, e.g. `#c:foods/cabbage`, `farmersdelight:beef_patty`, `farmersdelight:cod_roll` |
| OK | `dndecor:containers` | `create:logistics` | a Create item vault (Act 3) | 257 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/brass`, `#c:plates/brass` |
| OK | `dndecor:palette` | `create:kinetics` | andesite alloy, brass and sheets | 257 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/brass`, `#c:plates/brass` |
| OK | `dndecor:palette` | `create:kinetics` | cogwheels, flywheels, crushing wheels and millstones to dye | 257 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/brass`, `#c:plates/brass` |
| OK | `dndesires:fan_processing` | `create:kinetics` | encased fans and casings | 22 recipes, e.g. `#c:plates/brass`, `#c:storage_blocks/cardboard`, `create:andesite_alloy` |
| OK | `dndesires:fan_processing` | `create:processing` | andesite alloy and brass sheets | 22 recipes, e.g. `#c:plates/brass`, `#c:storage_blocks/cardboard`, `create:andesite_alloy` |
| OK | `dndesires:industrial_blocks` | `create:kinetics` | andesite alloy, Create's asphalt mix | 22 recipes, e.g. `#c:plates/brass`, `#c:storage_blocks/cardboard`, `create:andesite_alloy` |
| OK | `dndesires:machines` | `create:kinetics` | casings, gearshifts and Create machines as cores | 22 recipes, e.g. `#c:plates/brass`, `#c:storage_blocks/cardboard`, `create:andesite_alloy` |
| OK | `dndesires:machines` | `create:processing` | precision mechanisms, brass and gold sheets | 22 recipes, e.g. `#c:plates/brass`, `#c:storage_blocks/cardboard`, `create:andesite_alloy` |
| OK | `dndesires:stirling_engine` | `create:processing` | brass and zinc | 22 recipes, e.g. `#c:plates/brass`, `#c:storage_blocks/cardboard`, `create:andesite_alloy` |
| OK | `expandeddelight:pantry` | `farmersdelight:kitchen` | the pot and board | 12 recipes, e.g. `#c:foods/pasta`, `#c:foods/raw_bacon`, `farmersdelight:pie_crust` |
| OK | `exposure:photography` | `create:processing` | sequenced assembly develops film faster | 2 recipes, e.g. `#c:ingots/brass` |
| OK | `extendedae:addons` | `ae2:network` | interfaces, pattern providers, cables and processors | 94 recipes, e.g. `#ae2:all_certus_quartz`, `#ae2:all_quartz_dust`, `#ae2:glass_cable` |
| OK | `extendedae:addons` | `create:kinetics` | a mechanical piston in the extended machines | 8 recipes, e.g. `create:mechanical_piston` |
| OK | `garnished:kitchen` | `chemlib:elements` | salt (#c:dusts/sodium_chloride) | 32 recipes, e.g. `#c:dusts/sodium_chloride` |
| OK | `garnished:kitchen` | `create:processing` | wheat and cinder flour, bar of chocolate, pulp | 41 recipes, e.g. `create:bar_of_chocolate`, `create:cardboard`, `create:cinder_flour` |
| OK | `garnished:kitchen` | `farmersdelight:kitchen` | apple cider, cooked rice | `garnished:integration/glow_ink_roll` (Act 1 into Act 3) |
| OK | `gnkinetics:gears` | `create:kinetics` | Create shafts and cogwheels | `gnkinetics:crafting/cogstone` (Act 0 into Act 0) |
| OK | `interiors:seats` | `create:kinetics` | a Create seat in each colour | 64 recipes, e.g. `create:black_seat`, `create:blue_seat`, `create:brown_seat` |
| OK | `irons_spellbooks:scribing` | `create:processing` | brass sheets in the inscription table and scroll forge; every ink is a Create mixing recipe (heated from uncommon, superheated from epic) | 4 recipes, e.g. `#c:ingots/brass`, `#c:plates/brass` |
| OK | `light_bulb_addon_create_crafts_and__addions:fittings` | `create:processing` | electron tubes in the meters | `light_bulb_addon_create_crafts_and__addions:power_meter` (Act 1 into Act 3) |
| OK | `light_bulb_addon_create_crafts_and__addions:fittings` | `createaddition:power` | a capacitor in the fuse box | `light_bulb_addon_create_crafts_and__addions:fuse_box` (Act 3 into Act 3) |
| OK | `light_bulb_addon_create_crafts_and__addions:fittings` | `createaddition:rolling` | gold and electrum wire in fuses and breakers | 26 recipes, e.g. `#c:nuggets/electrum`, `#c:wires/electrum`, `#c:wires/gold` |
| OK | `light_bulb_addon_create_crafts_and__addions:high_voltage` | `createaddition:power` | a connector in every pylon arm | `light_bulb_addon_create_crafts_and__addions:pylon_arm` (Act 3 into Act 4) |
| OK | `light_bulb_addon_create_crafts_and__addions:street` | `create:processing` | Create brass and sheets | 22 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/brass`, `#c:plates/brass` |
| OK | `megacells:bulk` | `ae2:certus` | charged certus in sky steel | `extendedae:assembler/sky_steel` (Act 7 into Act 8) |
| OK | `megacells:bulk` | `ae2:meteorites` | sky stone in sky steel | `extendedae:assembler/sky_steel` (Act 1 into Act 8) |
| OK | `megacells:bulk` | `ae2:network` | the Resonium 4k component in the bulk component | `megacells:crafting/bulk_cell_component` (Act 7 into Act 8) |
| OK | `numismatics:banking` | `create:processing` | a precision mechanism in the terminal and each card | `numismatics:crafting/bank_terminal` (Act 2 into Act 2) |
| OK | `numismatics:depositors` | `create:processing` | a sturdy sheet in the brass one | `numismatics:crafting/brass_depositor` (Act 4 into Act 4) |
| OK | `numismatics:shops` | `create:processing` | brass casing and an electron tube | `numismatics:crafting/vendor` (Act 1 into Act 1) |
| OK | `offroad:wheels` | `create:processing` | casing, gearbox and belts | 14 recipes, e.g. `create:andesite_casing`, `create:belt_connector`, `create:crushing_wheel` |
| OK | `offroad:wheels` | `simulated:vehicles` | springs in the wheel mount | `offroad:wheel_mount` (Act 3 into Act 3) |
| OK | `oritech:atomic` | `ae2:network` | the advanced computing engine thinks with an AE2 calculation processor (weave, #759) | `oritech:atomicforge/advcomputer` (Act 7 into Act 8) |
| OK | `oritech:atomic` | `celestech:space` | the dubious container holds a CelesTech containment crystal (weave, #759) | `oritech:motor/dubios` (Act 8 into Act 8) |
| OK | `oritech:machines` | `create:kinetics` | machine core 1 is a ring of Create andesite casing (weave) | `oritech:crafting/core1` (Act 0 into Act 7) |
| OK | `oritech:machines` | `create:processing` | Create's crushed ore enters the fragment forge and pulverizer mid-chain, worth the raw ore (weave, #759) | `oritech:grinder/crushed/iron` (Act 1 into Act 7) |
| OK | `oritech:machines` | `create:processing` | Create's precision mechanism is the motor's gearing (weave) | `oritech:assembler/motor` (Act 2 into Act 7) |
| OK | `oritech:machines` | `createaddition:power` | every coil is wound from a Crafts & Additions copper spool (weave) | `oritech:assembler/magnet` (Act 1 into Act 7) |
| OK | `oritech:machines` | `createbiomass:biofuel` | bio-pellets for biopolymer (one biomass line) | 1 recipes, e.g. `createbiomass:bio_pellet` |
| OK | `oritech:oil` | `create:fluids` | the refinery module takes a Create fluid tank | 72 recipes, e.g. `#c:clumps/osmium`, `#c:clumps/uranium`, `create:andesite_casing` |
| OK | `pantographsandwires:catenary` | `create:processing` | andesite alloy and cogwheels | 6 recipes, e.g. `create:andesite_alloy`, `create:cogwheel` |
| OK | `petrolsparts:friction_heater` | `create:processing` | powdered obsidian in the high-friction compound | `petrolsparts:compacting/high_friction_compound` (Act 4 into Act 4) |
| OK | `petrolsparts:gearing` | `create:kinetics` | Create shafts | `petrolsparts:cutting/shaft_half_from_shaft` (Act 0 into Act 0) |
| OK | `railways:trains` | `create:trains` | railway casing, track and Create train parts | 138 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/brass`, `#c:plates/brass` |
| OK | `railways:trains` | `framedblocks:shapes` | a framed panel | 2 recipes, e.g. `framedblocks:framed_panel` |
| OK | `railways:trains` | `quark:woods` | Quark wood slabs for azalea, blossom and ancient tracks | 36 recipes, e.g. `#railways:compat_slabs/quark/ancient`, `#railways:compat_slabs/quark/azalea`, `#railways:compat_slabs/quark/blossom` |
| OK | `railways:trains` | `twilightforest:woods` | Twilight wood slabs for its tracks | 96 recipes, e.g. `#railways:compat_slabs/twilightforest/canopy`, `#railways:compat_slabs/twilightforest/darkwood`, `#railways:compat_slabs/twilightforest/mangrove` |
| OK | `rocketnautics:alloy` | `celestech:refining` | CelesTech's arc-furnace titanium ingots (#c:ingots/titanium) (weave) | `rocketnautics:mixing/titanium_alloy` (Act 8 into Act 9) |
| OK | `rocketnautics:alloy` | `create:processing` | heated mixing, pressing and copper casing | `rocketnautics:item_application/titanium_casing` (Act 0 into Act 9) |
| OK | `rocketnautics:rockets` | `create:processing` | electron tubes in the magnetic stabilizer | `exile_core:mechanical/rocketnautics/magnetic_stabilizer` (Act 1 into Act 9) |
| OK | `seeddelight:forage` | `farmersdelight:kitchen` | the cutting board and cooking pot | 16 recipes, e.g. `#c:foods/onion`, `farmersdelight:cabbage`, `farmersdelight:cabbage_leaf` |
| OK | `simulated:autopilot` | `create:processing` | brass in sequenced assembly | 64 recipes, e.g. `#c:nuggets/brass`, `#c:plates/brass`, `create:andesite_alloy` |
| OK | `simulated:vehicles` | `create:processing` | brass and andesite casing, iron sheet and the engine's sequenced assembly | `simulated:analog_transmission` (Act 1 into Act 3) |
| OK | `storagedrawers:drawers` | `create:processing` | brass in the controller and controller IO | `exile_core:mechanical/storagedrawers/controller` (Act 1 into Act 3) |
| OK | `tfmg:concrete` | `create:processing` | Create limestone crushed to limesand, cinder flour | `tfmg:crushing/limestone` (Act 1 into Act 1) |
| OK | `tfmg:industry` | `create:processing` | the coke oven is Create industrial iron (weave) | `tfmg:crafting/materials/coke_oven` (Act 1 into Act 1) |
| OK | `tfmg:industry` | `tconstruct:smeltery` | cast iron is poured into Tinkers casts (the Act 1 sand cast) | `tconstruct:smeltery/casting/metal/pig_iron/ingot_sand_cast` (Act 1 into Act 1) |
| OK | `twilightforest:materials` | `create:contraptions` | the carminite builder is a deployer | `twilightforest:carminite_builder` (Act 1 into Act 6) |
| UNCHECKED | `exile_tinkers:act0_tools` | `exile_core:pottery` | copper cast in moulds | our mods' recipes are not indexed |
| UNCHECKED | `tconstruct:tools` | `exile_tinkers:act0_tools` | cordage, bark and rawhide bindings as Act 0 materials | our mods' recipes are not indexed |

## Known gaps (each owned by an issue)

- `additionalstructures:structures`: dead end: nothing takes from it and it is no leaf (#589)
- `create_enchantment_industry:enchanting`: dead end: nothing takes from it and it is no leaf (#81)
- `undergarden:catacombs`: dead end: nothing takes from it and it is no leaf (#616)
- `undergarden:metals`: dead end: nothing takes from it and it is no leaf (#616)
- `undergarden:stoneborn`: dead end: nothing takes from it and it is no leaf (#617)
- `offroad:earthworks`: dead end: nothing takes from it and it is no leaf (#381)

## Seams in the recipes that no link declares

Recipe links (3 or more recipes) between two placed mods that the matrix doesn't name, leaving out vanilla on either side (the index holds Minecraft's and NeoForge's jars, `index_jars.py --vanilla`, so a vanilla or `#c:` tag is no one mod's part). Not an error: either declare the link (it is part of the weave) or leave it (incidental, such as a shared decorative block).

| Consumer | Supplier | Recipes | Example parts |
| --- | --- | --- | --- |
| botania | mysticalagriculture | 38 | `mysticalagriculture:elementium_essence`, `mysticalagriculture:manasteel_essence`, `mysticalagriculture:mystical_flower_essence`, `mysticalagriculture:terrasteel_essence` |
| createframed | alexscaves | 32 | `alexscaves:radon_lamp_black`, `alexscaves:radon_lamp_blue`, `alexscaves:radon_lamp_brown`, `alexscaves:radon_lamp_cyan` |
| farmersdelight | delightfulcreators | 28 | `delightfulcreators:incomplete_apple_pie`, `delightfulcreators:incomplete_bacon_and_eggs`, `delightfulcreators:incomplete_bacon_sandwich`, `delightfulcreators:incomplete_chicken_sandwich` |
| create | deeperdarker | 24 | `deeperdarker:gloomslate_copper_ore`, `deeperdarker:gloomslate_gold_ore`, `deeperdarker:gloomslate_iron_ore`, `deeperdarker:sculk_stone_copper_ore` |
| ae2 | mysticalagriculture | 18 | `mysticalagriculture:certus_quartz_essence`, `mysticalagriculture:fluix_essence`, `mysticalagriculture:sky_stone_essence` |
| aether | ascended_quark | 16 | `ascended_quark:aerogel_vertical_slab`, `ascended_quark:angelic_vertical_slab`, `ascended_quark:hellfire_vertical_slab`, `ascended_quark:holystone_brick_vertical_slab` |
| alexscaves | createframed | 16 | `createframed:framed_radon_lamp_black`, `createframed:framed_radon_lamp_blue`, `createframed:framed_radon_lamp_brown`, `createframed:framed_radon_lamp_cyan` |
| dndesires | createdieselgenerators | 16 | `createdieselgenerators:asphalt_block` |
| create | createframed | 14 | `#createframed:dyed_bound_cardboard_blocks`, `#createframed:dyed_cardboard_blocks`, `#createframed:horizontal_stained_framed_glass`, `#createframed:stained_framed_glass` |
| tconstruct | create | 14 | `#c:dusts/obsidian`, `create:honey_bucket`, `create:mechanical_piston`, `create:sticky_mechanical_piston` |
| tconstruct | mysticalagriculture | 14 | `mysticalagriculture:amethyst_bronze_essence`, `mysticalagriculture:cobalt_essence`, `mysticalagriculture:hepatizon_essence`, `mysticalagriculture:manyullyn_essence` |
| mcwholidays | supplementaries | 14 | `supplementaries:present_blue`, `supplementaries:present_cyan`, `supplementaries:present_green`, `supplementaries:present_magenta` |
| spawn | farmersdelight | 14 | `#c:foods/cabbage`, `farmersdelight:cooked_rice`, `farmersdelight:milk_bottle` |
| create | dndecor | 12 | `#c:create/dyed_display_boards`, `#c:create/dyed_flywheels`, `dndecor:black_cogwheel`, `dndecor:black_display_board` |
| goety | create | 12 | `create:deployer`, `create:mechanical_piston` |
| createdeco | light_bulb_addon_create_crafts_and__addions | 12 | `light_bulb_addon_create_crafts_and__addions:andesite_catwalk`, `light_bulb_addon_create_crafts_and__addions:andesite_catwalk_stairs`, `light_bulb_addon_create_crafts_and__addions:catwalk`, `light_bulb_addon_create_crafts_and__addions:catwalk_stairs` |
| create | mysticalagriculture | 10 | `mysticalagriculture:copper_essence`, `mysticalagriculture:gold_essence`, `mysticalagriculture:iron_essence`, `mysticalagriculture:limestone_essence` |
| culturaldelights | expandeddelight | 10 | `#c:dusts/cinnamon` |
| create | simulated | 8 | `simulated:incomplete_engine_assembly`, `simulated:incomplete_gyroscopic_mechanism`, `simulated:white_symmetric_sail` |
| twilightforest | mysticalagriculture | 8 | `mysticalagriculture:fiery_ingot_essence`, `mysticalagriculture:ironwood_essence`, `mysticalagriculture:knightmetal_essence`, `mysticalagriculture:steeleaf_essence` |
| exile_core | create | 8 | `#c:ingots/brass`, `create:andesite_casing`, `create:brass_casing`, `create:dough` |
| oritech | tfmg | 8 | `tfmg:fireproof_bricks` |
| create | oritech | 7 | `#c:ores/platinum`, `#c:ores/uranium`, `#c:raw_materials/platinum`, `#c:storage_blocks/raw_platinum` |
| dndecor | tconstruct | 7 | `#minecraft:axes` |
| immersive_melodies | create | 6 | `#c:ingots/brass`, `#c:plates/brass`, `#c:storage_blocks/brass` |
| naturalist | amcdelight | 6 | `amcdelight:blubber`, `amcdelight:game_cut`, `amcdelight:predator_cut` |
| exile_tinkers | deeperdarker | 6 | `deeperdarker:blooming_stem`, `deeperdarker:echo_log`, `deeperdarker:echo_wood` |
| seeddelight | expandeddelight | 6 | `#c:foods/milk` |
| exile_core | exile_wilderness | 6 | `#exile_wilderness:redwood_logs`, `exile_wilderness:redwood_planks`, `exile_wilderness:withy` |
| farmersdelight | create | 6 | `create:dough`, `create:wheat_flour` |
| farmersdelight | spawn | 6 | `spawn:date_log`, `spawn:rotten_log`, `spawn:rotten_wood` |
| farmersdelight | deeperdarker | 6 | `deeperdarker:blooming_stem`, `deeperdarker:echo_log`, `deeperdarker:echo_wood` |
| weather2 | create | 6 | `#c:ingots/brass`, `create:electron_tube`, `create:precision_mechanism` |
| create | create_confectionery | 5 | `create_confectionery:chocolate_bricks`, `create_confectionery:chocolate_bricks_slab`, `create_confectionery:chocolate_bricks_stairs` |
| enderio | create | 4 | `#c:dusts/obsidian` |
| petrolsparts | gnkinetics | 4 | `gnkinetics:shaftless_cogwheel`, `gnkinetics:shaftless_large_cogwheel` |
| light_bulb_addon_create_crafts_and__addions | createdieselgenerators | 4 | `createdieselgenerators:asphalt_block` |
| chemlib | expandeddelight | 4 | `expandeddelight:salt_rock` |
| create_new_age | create | 4 | `create:fluid_pipe` |
| amcdelight | naturalist | 4 | `naturalist:fat` |
| naturalist | accdelight | 4 | `accdelight:gloom_cut`, `accdelight:vesper_strips` |
| simulated | chemlib | 4 | `#c:plates/silver` |
| create_dragons_plus | create | 4 | `create:copper_sheet`, `create:item_drain` |
| quark | supplementaries | 4 | `supplementaries:feather_block`, `supplementaries:soap` |
| exile_core | oritech | 4 | `#c:ingots/prometheum`, `oritech:machine_core_1`, `oritech:motor`, `oritech:processing_unit` |
| exile_core | alloyed | 4 | `#c:plates/bronze` |
| exile_core | enderio | 4 | `enderio:conduit_binder` |
| alloyed | tconstruct | 4 | `#tconstruct:casts/multi_use/ingot`, `#tconstruct:casts/multi_use/nugget`, `#tconstruct:casts/single_use/ingot`, `#tconstruct:casts/single_use/nugget` |
| alloyed | light_bulb_addon_create_crafts_and__addions | 4 | `light_bulb_addon_create_crafts_and__addions:steel_door`, `light_bulb_addon_create_crafts_and__addions:steel_hatch` |
| accdelight | naturalist | 4 | `naturalist:fat` |
| mysticalagriculture | ae2 | 4 | `#c:gems/certus_quartz` |
| mcwholidays | chipped | 4 | `chipped:orange_oak_leaves`, `chipped:red_oak_leaves` |
| garnished | expandeddelight | 4 | `expandeddelight:peanut` |
| dndesires | alloyed | 4 | `#c:plates/bronze` |
| celestech | tfmg | 4 | `tfmg:fireproof_bricks` |
| create | createdeco | 3 | `createdeco:black_placard`, `createdeco:blue_placard`, `createdeco:brown_placard`, `createdeco:cyan_placard` |
| chemlib | supplementaries | 3 | `#c:dusts/ash` |
| tconstruct | farmersdelight | 3 | `farmersdelight:rope` |

## Excluded

| Mod | Family | Why |
| --- | --- | --- |
| `accessories` | aether | Embedded in the Aether for its accessory slots; every Aether accessory is cut and its tab hidden (accessories are Curios). |
| `almostunified` | materials | Library and config only: it folds duplicate materials into the canonical item; no content of its own. |
| `apothic_attributes` | gear | Attribute library (crit, life steal, armour pierce) that affixes and gems roll on; its potion effects ride on Core's alchemy flasks. No items of its own. |
| `apothic_spawners` | gear | Spawner module cut by config (#49): runes and modifiers removed, spawners stay fixed. Inert; may leave the manifest. |
| `better_material` | materials | All content cut (material scrap, auto tuff); its tuff crushing override goes back to Create's. |
| `betterdeserttemples` | bosses | All content cut: its structure set is off (frequency 0 in Exile Wilderness), replaced by the Reliquary (#157); the jar leaves the roster once the rebuild passes the tour. |
| `betterwitchhuts` | bosses | All content cut: its structure set is off (frequency 0 in Exile Wilderness), replaced by the hedge hut (#157); the jar leaves the roster once the rebuild passes the tour. |
| `blueprint` | nature | Library for Autumnity (Team Abnormals): its modded biome slices place Autumnity's biomes; its one block, the template chest, is technical and hidden. |
| `codxlib` | fauna | Library for Alex's Mobs. |
| `coroutil` | nature | Library for Weather, Storms & Tornadoes. |
| `create_better_motors` | create-power | All content cut: stat tiers of the Crafts & Additions motor and alternator plus an off-table ore. |
| `create_mixed_casing` | create-core | All content cut: merged into Create Encased (wave 3, design call 9). |
| `create_power_loader` | create-core | All content cut (#72): chunk keeping is Exile Commons' towns and Outpost Deeds; Create trains run through unloaded chunks without a loader. |
| `create_stats` | create-power | All content cut: a third wire, battery and motor network with readouts in RPM and su. |
| `create_wooden_sails` | decor | All content cut: its 11 sail recipes are removed for Create: Things and Misc's wooden sails (ruling R5). |
| `createbb` | materials | No longer in the pack: Broken Bad was removed (materials design call 3); reagents are ChemLib compounds, effects Exile Core flasks. |
| `createchromaticreturn` | materials | All items merged into Create's own chromatic compound, refined radiance and shadow steel; its three rewritten mixer recipes make Create's items (create-core places them). |
| `createcontraptionterminals` | storage | No items of its own; its terminal mechanic is inert until retooled onto Exile stockpiles and AE2 (#73). |
| `createmadlab` | materials | No longer in the pack: Mad Lab was removed with Broken Bad (materials design call 3). |
| `createmetallurgy` | materials | All content cut or merged: the foundry and casting go to the Tinkers smeltery and Create mixer, its steel, coke, dusts and tungsten into Alloyed, TFMG and ChemLib. |
| `createornithopterglider` | vehicles | Cut (Ian, 2026-11-29: "Paraglider early, cut glider"): Paragliders is the one glider. |
| `createschematicchecker` | create-core | QoL: compares a placed build with its schematic; no content of its own. |
| `createtrackmap` | vehicles | A web map served outside the game, disabled by config (vehicles design call 4 recommends dropping it); no items. |
| `creatingspace` | late-tech | Dropped from the pack (hook 11, #120): design call 1 gives space to Cosmonautics and CelesTech. |
| `cucumber` | nature | Library for Mystical Agriculture. |
| `cumulus_menus` | aether | Embedded in the Aether: its title-screen menus. |
| `curios` | storage | Library: the accessory and back slots (the backpack is worn there); no items of its own. |
| `endercore` | wiring | Library for Ender IO; no content. |
| `exile_compat` | exile | Mixin patches between other mods; no content. |
| `exile_lens` | exile | Dev-only screenshot client; not in the pack. |
| `extendedwrenches` | create-core | All content cut: a second wrench; Create's wrench is the one (wave 3). |
| `fragmentum` | depths | Library for Aquamirae. |
| `frogport_overhaul` | create-core | No items: it reworks how Create's frogports behave (counted under create:packages). |
| `guideme` | magic | Guide library for AE2; its item is hidden. |
| `hapi` | fauna | Library for Hybrid Birds. |
| `infiniverse` | ars | Dimension library bundled in the Ars jar; registers no content (the planarium that used it is cut). |
| `integrated_api` | aether | Library for Integrated Aether's structures; no content of its own. |
| `irons_lib` | magic | Library for Iron's Spells; its two blocks are Patreon cosmetics and cut. |
| `irons_patreon_lib` | magic | Iron's Patreon cosmetics inside Iron's Lib; both blocks cut. |
| `lithostitched` | bosses | World generation library; no content. |
| `mantle` | gear | Neo Mantle: library for Neo Tinkers'; no content. |
| `mechanicals` | create-core | Library (Mechanicals Lib) for Create Mechanical Extruder; its one item is hidden. |
| `modonomicon` | vitae | Library for Neo Vitae's guide book (Scriptura Vitae); the book stays until the Ledger holds it. |
| `moogs_structures` | bosses | Library for Moog's Voyager Structures; no content. |
| `moonlight` | weathering | Library for Immersive Weathering (and Supplementaries): dynamic wood and leaves sets, configs; no content of its own. |
| `moremobvariants` | fauna | Coats and small traits on vanilla mobs by biome; no items, blocks or entities. |
| `nitrogen_internals` | aether | Embedded in the Aether: its shared library. |
| `ntgl` | guns | Runtime library for Create: Gunsmithing; its own items and example guns are cut. |
| `nuggets` | ars | Library bundled in the Ars jar; registers no content. |
| `patchouli` | magic | Book library (Apotheosis, Botania); its books are hidden for the Ledger. |
| `petrolpark` | create-core | Library for Petrol's Parts; its shared items are hidden or internal, and its drying rack is cut for Twilight Forest's. |
| `polymorph` | storage | QoL with no content: picks between recipes that unification leaves in conflict. |
| `powergrid` | create-power | All content cut: a second electricity system; its logic parts are Exile Core wiring's job (design call 1). |
| `railwaysuntold` | vehicles | Not added on purpose (ROSTER): it froze the server 40-140 s per route and broke Dynamic Trees. |
| `resourcefulconfig` | fauna | Config library. |
| `smart_bounds` | create-core | QoL: easier schematic bounds selection; no content of its own. |
| `sophisticatedcore` | storage | Library for Sophisticated Backpacks; its two items are cut. |
| `struts` | create-core | Library (Strut Your Stuff) for Create: Bits 'n' Bobs; no content of its own. |
| `toms_storage` | storage | Library pulled in by Contraption Terminals; its one block is hidden (a second storage network, #49). |
| `trashslot` | storage | An inventory-screen slot that deletes items; no items or blocks (the job of the cut Trash Cans). |
| `yet_another_config_lib_v3` | fauna | Config library. |
| `zeta` | quark | Library for Quark; no content of its own. |
