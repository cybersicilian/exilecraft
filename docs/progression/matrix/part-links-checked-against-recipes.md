# The compatibility matrix: Part links checked against recipes

_A part of [matrix.md](../matrix.md), split there to stay under the size limit._

## Part links checked against recipes

| | Consumer | Supplier | What | Recipes |
| --- | --- | --- | --- | --- |
| OK | `ae2:certus` | `oritech:machines` | the charger charges by induction through an Oritech coil (weave) | `ae2:network/blocks/crystal_processing_charger` (Act 7 into Act 7) |
| OK | `ae2:network` | `create:processing` | the inscriber is a Create mechanical press (weave) | `ae2:network/blocks/inscribers` (Act 1 into Act 7) |
| OK | `ae2:network` | `createaddition:power` | the energy acceptor buffers in a Crafts & Additions capacitor (weave) | `ae2:network/blocks/energy_energy_acceptor` (Act 3 into Act 7) |
| OK | `ae2:network` | `extendedae:addons` | ExtendedAE's quartz blend is the one silicon recipe | `extendedae:blasting/quartz_blend` (Act 7 into Act 7) |
| OK | `ae2:spatial` | `celestech:stellar` | the quantum ring entangles through a CelesTech quantum circuit (weave, #759) | `ae2:network/blocks/quantum_ring` (Act 9 into Act 9) |
| OK | `ae2:spatial` | `oritech:atomic` | prometheum in the quantum ring, spatial IO port and wireless receiver | `ae2:network/blocks/quantum_ring` (Act 9 into Act 9) |
| OK | `ae2wtlib:wireless` | `ae2:network` | terminals, energy cells and processors | 10 recipes, e.g. `ae2:advanced_card`, `ae2:annihilation_plane`, `ae2:energy_cell` |
| OK | `ae2wtlib:wireless` | `ae2:spatial` | the wireless receiver; the quantum ring for the bridge card | `ae2wtlib:pattern_access/wireless_pattern_access_terminal` (Act 9 into Act 9) |
| OK | `aeronautics:airships` | `create:processing` | crushing and mixing the blend | 19 recipes, e.g. `#c:plates/brass`, `#c:plates/iron`, `create:andesite_alloy` |
| OK | `aeronautics:propellers` | `create:kinetics` | Create's propeller and shafts | `aeronautics:andesite_propeller` (Act 1 into Act 3) |
| OK | `aeronautics:smart_propellers` | `simulated:autopilot` | the gyroscopic mechanism | `aeronautics:gyroscopic_propeller_bearing` (Act 5 into Act 5) |
| OK | `alloyed:alloys` | `chemlib:elements` | tin for bronze | `alloyed:mixing/bronze_ingot` (Act 1 into Act 3) |
| OK | `apotheosis:affixes` | `tconstruct:tools` | the salvaging table takes a Tinkers pick head and small axe head | 4 recipes, e.g. `tconstruct:kama`, `tconstruct:pick_head`, `tconstruct:small_axe_head` |
| OK | `apotheosis:gems` | `tconstruct:tools` | the gem cutting table takes a kama (was shears) | 4 recipes, e.g. `tconstruct:kama`, `tconstruct:pick_head`, `tconstruct:small_axe_head` |
| OK | `ars_nouveau:glyphs` | `create:contraptions` | glyphs are built from Create parts: mechanical piston (Gust), deployer (Place Block), funnel (Toss), content observer (item detector) | `ars_nouveau:glyph_place_block` (Act 1 into Act 3) |
| OK | `bellsandwhistles:train_dressing` | `create:processing` | brass and andesite alloy | 60 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/brass`, `#c:nuggets/copper` |
| OK | `botania:mana` | `create:contraptions` | the spreader turntable turns on a sticky mechanical piston | `botania:spreader_turntable` (Act 1 into Act 3) |
| OK | `brewinandchewin:keg` | `farmersdelight:crops` | crops and mushrooms as ingredients | 24 recipes, e.g. `#c:crops/tomato`, `#c:foods/cabbage`, `#c:foods/onion` |
| OK | `celestech:implants` | `chemlib:elements` | iridium plates in the upper implant tables | `celestech:mesa/mesa_implantes_4` (Act 9 into Act 9) |
| OK | `celestech:refining` | `create:kinetics` | a mechanical piston in the rolling mill and the resonant pulverizer | `celestech:mesa/compresor` (Act 0 into Act 8) |
| OK | `celestech:refining` | `rocketnautics:titanium_ore` | raw titanium crushes to ilmenite dust (weave) | `celestech:crushing/raw_titanium` (Act 8 into Act 8) |
| OK | `celestech:space` | `ae2:network` | and is driven by an AE2 engineering processor (weave) | `celestech:mesa/ensamblador_fabricador` (Act 7 into Act 8) |
| OK | `celestech:space` | `oritech:machines` | the structure assembler runs on an Oritech motor (weave) | `celestech:mesa/ensamblador_fabricador` (Act 7 into Act 8) |
| OK | `cgs:heavy_guns` | `create:processing` | precision mechanisms and pressed sheets | 33 recipes, e.g. `#c:nuggets/copper`, `#c:plates/brass`, `#c:plates/copper` |
| OK | `complicated_bees:apiary` | `chemlib:elements` | silver (stand-in for the Royal Comb) | 8 recipes, e.g. `#c:ingots/silver` |
| OK | `complicated_bees:apiary` | `create:processing` | brass for the analyzer | 12 recipes, e.g. `#c:ingots/brass`, `#c:plates/brass`, `#c:plates/copper` |
| OK | `complicated_bees:mellarium` | `alloyed:alloys` | bronze plates | 8 recipes, e.g. `#c:ingots/steel`, `#c:plates/bronze`, `#c:plates/steel` |
| OK | `computercraft:colour` | `create:processing` | a precision mechanism | 36 recipes, e.g. `#c:plates/brass`, `#c:plates/iron`, `create:electron_tube` |
| OK | `computercraft:computers` | `create:processing` | an electron tube for the logic | 36 recipes, e.g. `#c:plates/brass`, `#c:plates/iron`, `create:electron_tube` |
| OK | `create:processing` | `tfmg:industry` | TFMG lead and nickel ores crushed into Create's crushed ores | `create:crushing/lead_ore` (Act 2 into Act 2) |
| OK | `create_confectionery:chocolate` | `create:processing` | bar of chocolate, wheat and cinder flour | 6 recipes, e.g. `create:bar_of_chocolate`, `create:cinder_flour`, `create:wheat_flour` |
| OK | `create_confectionery:chocolate` | `farmersdelight:kitchen` | hot cocoa | `create_confectionery:soothing_hot_chocolate_recipe` (Act 1 into Act 3) |
| OK | `create_connected:controls` | `create:processing` | electron tube and golden sheet in the control chip | `create_connected:sequenced_assembly/control_chip` (Act 1 into Act 2) |
| OK | `create_connected:kinetics` | `create:kinetics` | Create shafts, cogs and casing | 60 recipes, e.g. `#c:plates/iron`, `create:andesite_casing`, `create:blaze_cake` |
| OK | `create_connected:storage` | `create:kinetics` | Create casing and parts | 60 recipes, e.g. `#c:plates/iron`, `create:andesite_casing`, `create:blaze_cake` |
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
| OK | `createbigcannons:artillery` | `create:kinetics` | andesite casing, shafts and a blaze burner | 78 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/copper`, `#c:plates/brass` |
| OK | `createbigcannons:munitions` | `create:processing` | brass and the millstone's nitropowder | 78 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/copper`, `#c:plates/brass` |
| OK | `createcafe:drinks` | `create:processing` | wheat flour, milling, mixing | 9 recipes, e.g. `#c:flours/wheat`, `create:polished_cut_diorite_slab`, `create:polished_cut_limestone_slab` |
| OK | `createcasing:encased` | `create:kinetics` | Create gearboxes, shafts and cogs | `createcasing:crafting/configurable_gearbox` (Act 0 into Act 1) |
| OK | `createcobblestone:generator` | `create:contraptions` | a mechanical drill in the generator | `createcobblestone:mechanical_generator` (Act 1 into Act 1) |
| OK | `createdeco:metal_decor` | `create:kinetics` | andesite alloy, brass and metal sheets | 272 recipes, e.g. `#c:ingots/andesite_alloy`, `#c:ingots/brass`, `#c:ingots/zinc` |
| OK | `createdeco:shipping_containers` | `create:logistics` | a Create item vault (Act 3) | 272 recipes, e.g. `#c:ingots/andesite_alloy`, `#c:ingots/brass`, `#c:ingots/zinc` |
| OK | `createdieselgenerators:asphalt` | `oritech:oil` | heavy oil from the refinery | `createdieselgenerators:crafting/asphalt_block` (Act 7 into Act 7) |
| OK | `createdieselgenerators:burner` | `create:burner` | an empty blaze burner in the liquid burner | `createdieselgenerators:crafting/burner` (Act 1 into Act 3) |
| OK | `createdieselgenerators:engines` | `create:fluids` | a Create fluid tank in the engine | `createdieselgenerators:crafting/diesel_engine` (Act 1 into Act 7) |
| OK | `createdieselgenerators:fuels` | `create:kinetics` | andesite alloy in the basin lid | `createdieselgenerators:crafting/basin_lid` (Act 0 into Act 1) |
| OK | `createdieselgenerators:fuels` | `garnished:nuts` | peanuts pressed into plant oil (a second input from Act 3; seeds give it at Act 1) | 1 recipes, e.g. `garnished:garnish_powder`, `garnished:peanut` |
| OK | `createframed:framed_glass_and_cardboard` | `create:processing` | Create's framed glass, cardboard and pulp | 263 recipes, e.g. `create:bound_cardboard_block`, `create:cardboard`, `create:cardboard_block` |
| OK | `creategbd:turrets` | `create:kinetics` | a shaft | 4 recipes, e.g. `create:shaft`, `create:zinc_nugget` |
| OK | `creategoggles:goggles` | `create:processing` | Create's goggles and brass sheets | 2 recipes, e.g. `#c:plates/brass`, `create:goggles` |
| OK | `createharmonics:jukebox` | `create:processing` | brass, electron tubes, a precision mechanism, polished rose quartz | 7 recipes, e.g. `#c:ingots/brass`, `#c:plates/iron`, `create:andesite_alloy` |
| OK | `createhorsepower:horse_crank` | `create:kinetics` | a cogwheel in the crank | `createhorsepower:horse_crank` (Act 0 into Act 1) |
| OK | `createoreexcavation:veins` | `create:kinetics` | a mechanical drill and brass casing in the drilling machine | `createoreexcavation:drilling_machine` (Act 1 into Act 8) |
| OK | `createrailwaysnavigator:navigator` | `create:trains` | railway casing, display board, precision mechanism | 10 recipes, e.g. `#c:ingots/zinc`, `#c:plates/copper`, `#c:plates/iron` |
| OK | `delightfulcreators:kitchen` | `create:processing` | the mixer, spout and deployer recipes | 5 recipes, e.g. `#c:plates/iron`, `create:andesite_casing`, `create:shaft` |
| OK | `delightfulcreators:kitchen` | `farmersdelight:kitchen` | the dishes and intermediates it automates | 100 recipes, e.g. `#c:crops/onion`, `#c:crops/tomato`, `#c:foods/cabbage` |
| OK | `dndecor:containers` | `create:logistics` | a Create item vault (Act 3) | 279 recipes, e.g. `#c:ingots/brass`, `#c:ingots/zinc`, `#c:nuggets/brass` |
| OK | `dndecor:palette` | `create:kinetics` | andesite alloy, brass and sheets | 279 recipes, e.g. `#c:ingots/brass`, `#c:ingots/zinc`, `#c:nuggets/brass` |
| OK | `dndecor:palette` | `create:kinetics` | cogwheels, flywheels, crushing wheels and millstones to dye | 279 recipes, e.g. `#c:ingots/brass`, `#c:ingots/zinc`, `#c:nuggets/brass` |
| OK | `dndesires:fan_processing` | `create:kinetics` | encased fans and casings | 18 recipes, e.g. `#c:ingots/zinc`, `#c:plates/brass`, `#c:plates/iron` |
| OK | `dndesires:fan_processing` | `create:processing` | andesite alloy and brass sheets | 18 recipes, e.g. `#c:ingots/zinc`, `#c:plates/brass`, `#c:plates/iron` |
| OK | `dndesires:industrial_blocks` | `create:kinetics` | andesite alloy, Create's asphalt mix | 18 recipes, e.g. `#c:ingots/zinc`, `#c:plates/brass`, `#c:plates/iron` |
| OK | `dndesires:machines` | `create:kinetics` | casings, gearshifts and Create machines as cores | 18 recipes, e.g. `#c:ingots/zinc`, `#c:plates/brass`, `#c:plates/iron` |
| OK | `dndesires:machines` | `create:processing` | precision mechanisms, brass and gold sheets | 18 recipes, e.g. `#c:ingots/zinc`, `#c:plates/brass`, `#c:plates/iron` |
| OK | `dndesires:stirling_engine` | `create:processing` | brass and zinc | 18 recipes, e.g. `#c:ingots/zinc`, `#c:plates/brass`, `#c:plates/iron` |
| OK | `expandeddelight:pantry` | `farmersdelight:kitchen` | the pot and board | 20 recipes, e.g. `#c:crops/onion`, `#c:crops/tomato`, `#c:foods/pasta` |
| OK | `exposure:photography` | `create:processing` | sequenced assembly develops film faster | 2 recipes, e.g. `#c:ingots/brass` |
| OK | `extendedae:addons` | `ae2:network` | interfaces, pattern providers, cables and processors | 96 recipes, e.g. `#ae2:all_certus_quartz`, `#ae2:all_quartz_dust`, `#ae2:glass_cable` |
| OK | `extendedae:addons` | `create:kinetics` | a mechanical piston in the extended machines | 8 recipes, e.g. `create:mechanical_piston` |
| OK | `garnished:kitchen` | `chemlib:elements` | salt (#c:dusts/sodium_chloride) | 32 recipes, e.g. `#c:dusts/sodium_chloride` |
| OK | `garnished:kitchen` | `create:processing` | wheat and cinder flour, bar of chocolate, pulp | 41 recipes, e.g. `create:bar_of_chocolate`, `create:cardboard`, `create:cinder_flour` |
| OK | `garnished:kitchen` | `farmersdelight:kitchen` | apple cider, cooked rice | `garnished:integration/glow_ink_roll` (Act 1 into Act 3) |
| OK | `gnkinetics:gears` | `create:kinetics` | Create shafts and cogwheels | `gnkinetics:crafting/cogstone` (Act 0 into Act 0) |
| OK | `interiors:seats` | `create:kinetics` | a Create seat in each colour | 64 recipes, e.g. `create:black_seat`, `create:blue_seat`, `create:brown_seat` |
| OK | `irons_spellbooks:scribing` | `chemlib:elements` | silver in uncommon ink | 17 recipes, e.g. `#c:ingots/platinum`, `#c:ingots/silver` |
| OK | `irons_spellbooks:scribing` | `create:processing` | brass sheets in the inscription table and scroll forge; every ink is a Create mixing recipe (heated from uncommon, superheated from epic) | 4 recipes, e.g. `#c:ingots/brass`, `#c:plates/brass` |
| OK | `irons_spellbooks:spells` | `chemlib:elements` | silver in the Ironbound Tome (the Field tome stand-in); cobalt and platinum rebind the Grimoire and Codex | 17 recipes, e.g. `#c:ingots/platinum`, `#c:ingots/silver` |
| OK | `irons_spellbooks:wards` | `chemlib:elements` | silver in the five crafted ward rings | 17 recipes, e.g. `#c:ingots/platinum`, `#c:ingots/silver` |
| OK | `light_bulb_addon_create_crafts_and__addions:fittings` | `create:processing` | electron tubes in the meters | `light_bulb_addon_create_crafts_and__addions:power_meter` (Act 1 into Act 3) |
| OK | `light_bulb_addon_create_crafts_and__addions:fittings` | `createaddition:power` | a capacitor in the fuse box | `light_bulb_addon_create_crafts_and__addions:fuse_box` (Act 3 into Act 3) |
| OK | `light_bulb_addon_create_crafts_and__addions:fittings` | `createaddition:rolling` | gold and electrum wire in fuses and breakers | 54 recipes, e.g. `#c:ingots/electrum`, `#c:nuggets/electrum`, `#c:wires/copper` |
| OK | `light_bulb_addon_create_crafts_and__addions:high_voltage` | `createaddition:power` | a connector in every pylon arm | `light_bulb_addon_create_crafts_and__addions:pylon_arm` (Act 3 into Act 4) |
| OK | `light_bulb_addon_create_crafts_and__addions:street` | `create:processing` | Create brass and sheets | 84 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/brass`, `#c:nuggets/copper` |
| OK | `megacells:bulk` | `ae2:certus` | charged certus in sky steel | `extendedae:assembler/sky_steel` (Act 7 into Act 8) |
| OK | `megacells:bulk` | `ae2:meteorites` | sky stone in sky steel | `extendedae:assembler/sky_steel` (Act 1 into Act 8) |
| OK | `megacells:bulk` | `ae2:network` | the Resonium 4k component in the bulk component | `megacells:crafting/bulk_cell_component` (Act 7 into Act 8) |
| OK | `numismatics:banking` | `create:processing` | a precision mechanism in the terminal and each card | `numismatics:crafting/bank_terminal` (Act 2 into Act 2) |
| OK | `numismatics:depositors` | `create:processing` | a sturdy sheet in the brass one | `numismatics:crafting/brass_depositor` (Act 4 into Act 4) |
| OK | `numismatics:shops` | `create:processing` | brass casing and an electron tube | `numismatics:crafting/vendor` (Act 1 into Act 1) |
| OK | `offroad:wheels` | `create:processing` | casing, gearbox and belts | 14 recipes, e.g. `#c:plates/iron`, `create:andesite_casing`, `create:belt_connector` |
| OK | `offroad:wheels` | `simulated:vehicles` | springs in the wheel mount | `offroad:wheel_mount` (Act 3 into Act 3) |
| OK | `oritech:atomic` | `ae2:network` | the advanced computing engine thinks with an AE2 calculation processor (weave, #759) | `oritech:atomicforge/advcomputer` (Act 7 into Act 8) |
| OK | `oritech:atomic` | `celestech:space` | the dubious container holds a CelesTech containment crystal (weave, #759) | `oritech:motor/dubios` (Act 8 into Act 8) |
| OK | `oritech:machines` | `create:kinetics` | machine core 1 is a ring of Create andesite casing (weave) | `oritech:crafting/core1` (Act 0 into Act 7) |
| OK | `oritech:machines` | `create:processing` | Create's crushed ore enters the fragment forge and pulverizer mid-chain, worth the raw ore (weave, #759) | `oritech:grinder/crushed/iron` (Act 1 into Act 7) |
| OK | `oritech:machines` | `create:processing` | Create's precision mechanism is the motor's gearing (weave) | `oritech:assembler/motor` (Act 2 into Act 7) |
| OK | `oritech:machines` | `createaddition:power` | every coil is wound from a Crafts & Additions copper spool (weave) | `oritech:assembler/magnet` (Act 1 into Act 7) |
| OK | `oritech:machines` | `createbiomass:biofuel` | bio-pellets for biopolymer (one biomass line) | 1 recipes, e.g. `createbiomass:bio_pellet` |
| OK | `oritech:oil` | `create:fluids` | the refinery module takes a Create fluid tank | 66 recipes, e.g. `#c:clumps/osmium`, `#c:nuggets/copper`, `#c:plates/copper` |
| OK | `pantographsandwires:catenary` | `create:processing` | andesite alloy and cogwheels | 22 recipes, e.g. `#c:nuggets/zinc`, `#c:plates/iron`, `create:andesite_alloy` |
| OK | `petrolsparts:friction_heater` | `create:processing` | powdered obsidian in the high-friction compound | `petrolsparts:compacting/high_friction_compound` (Act 4 into Act 4) |
| OK | `petrolsparts:gearing` | `create:kinetics` | Create shafts | `petrolsparts:cutting/shaft_half_from_shaft` (Act 0 into Act 0) |
| OK | `railways:trains` | `create:trains` | railway casing, track and Create train parts | 336 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/brass`, `#c:nuggets/zinc` |
| OK | `railways:trains` | `framedblocks:shapes` | a framed panel | 2 recipes, e.g. `framedblocks:framed_panel` |
| OK | `railways:trains` | `quark:woods` | Quark wood slabs for azalea, blossom and ancient tracks | 36 recipes, e.g. `#railways:compat_slabs/quark/ancient`, `#railways:compat_slabs/quark/azalea`, `#railways:compat_slabs/quark/blossom` |
| OK | `railways:trains` | `twilightforest:woods` | Twilight wood slabs for its tracks | 84 recipes, e.g. `#railways:compat_slabs/twilightforest/canopy`, `#railways:compat_slabs/twilightforest/darkwood`, `#railways:compat_slabs/twilightforest/minewood` |
| OK | `rocketnautics:alloy` | `celestech:refining` | CelesTech's arc-furnace titanium ingots (#c:ingots/titanium) (weave) | `rocketnautics:mixing/titanium_alloy` (Act 8 into Act 9) |
| OK | `rocketnautics:alloy` | `create:processing` | heated mixing, pressing and copper casing | `rocketnautics:item_application/titanium_casing` (Act 0 into Act 9) |
| OK | `rocketnautics:rockets` | `create:processing` | electron tubes in the magnetic stabilizer | `exile_core:mechanical/rocketnautics/magnetic_stabilizer` (Act 1 into Act 9) |
| OK | `seeddelight:forage` | `farmersdelight:kitchen` | the cutting board and cooking pot | 16 recipes, e.g. `#c:foods/onion`, `farmersdelight:cabbage`, `farmersdelight:cabbage_leaf` |
| OK | `simulated:autopilot` | `create:processing` | brass in sequenced assembly | 74 recipes, e.g. `#c:nuggets/brass`, `#c:nuggets/copper`, `#c:plates/brass` |
| OK | `simulated:vehicles` | `create:processing` | brass and andesite casing, iron sheet and the engine's sequenced assembly | `simulated:analog_transmission` (Act 1 into Act 3) |
| OK | `storagedrawers:drawers` | `create:processing` | brass in the controller and controller IO | `exile_core:mechanical/storagedrawers/controller` (Act 1 into Act 3) |
| OK | `superbwarfare:emplacements` | `create:processing` | precision mechanisms | 28 recipes, e.g. `#c:plates/brass`, `#c:plates/copper`, `create:precision_mechanism` |
| OK | `superbwarfare:vehicles` | `createaddition:power` | electric motors | 4 recipes, e.g. `createaddition:electric_motor` |
| OK | `tfmg:concrete` | `create:processing` | Create limestone crushed to limesand, cinder flour | `tfmg:crushing/limestone` (Act 1 into Act 1) |
| OK | `tfmg:industry` | `create:processing` | the coke oven is Create industrial iron (weave) | `tfmg:crafting/materials/coke_oven` (Act 1 into Act 1) |
| OK | `tfmg:industry` | `tconstruct:smeltery` | cast iron is poured into Tinkers casts (the Act 1 sand cast) | `tconstruct:smeltery/casting/metal/pig_iron/ingot_sand_cast` (Act 1 into Act 1) |
| OK | `twilightforest:materials` | `create:contraptions` | the carminite builder is a deployer | `twilightforest:carminite_builder` (Act 1 into Act 6) |
| UNCHECKED | `ars_additions:ender_jar` | `ars_nouveau:source` | a Source jar is its base | `ars_additions` is not in the content index |
| UNCHECKED | `autumnity:pumpkins` | `minecraft:redstone` | a redstone torch (Act 1) | `autumnity` is not in the content index |
| UNCHECKED | `cccbridge:bridge` | `create:logistics` | the display sources the Target block reads | `cccbridge` is not in the content index |
| UNCHECKED | `clay:warband` | `irons_spellbooks:scribing` | common ink writes the word on the clay | `clay` is not in the content index |
| UNCHECKED | `createarscompact:sorcerer_burner` | `ars_nouveau:apparatus` | the source tube is made at the enchanting apparatus | `createarscompact` is not in the content index |
| UNCHECKED | `createarscompact:sorcerer_burner` | `create:processing` | a precision mechanism and electron tube in the engine and tubes | `createarscompact` is not in the content index |
| UNCHECKED | `exile_tinkers:act0_tools` | `exile_core:pottery` | copper cast in moulds | our mods' recipes are not indexed |
| UNCHECKED | `farmers_spell:gluttony` | `farmersdelight:kitchen` | the cooking pot, dough and sauces | `farmers_spell` is not in the content index |
| UNCHECKED | `not_enough_glyphs:glyphs` | `ars_nouveau:source` | essences in every glyph recipe | `not_enough_glyphs` is not in the content index |
| UNCHECKED | `schematicenergistics:cannon_interface` | `ae2:network` | an ME interface and an engineering processor in its recipes | `schematicenergistics` is not in the content index |
| UNCHECKED | `schematicenergistics:cannon_interface` | `create:kinetics` | brass casing, cogwheels and andesite alloy | `schematicenergistics` is not in the content index |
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
| furniture | bloomingnature | 176 | `bloomingnature:aspen_planks`, `bloomingnature:aspen_slab`, `bloomingnature:baobab_planks`, `bloomingnature:baobab_slab` |
| hearth_and_timber | bloomingnature | 152 | `bloomingnature:aspen_planks`, `bloomingnature:aspen_slab`, `bloomingnature:baobab_planks`, `bloomingnature:baobab_slab` |
| createcasing | chemlib | 99 | `#c:plates/zinc` |
| celestech | alloyed | 97 | `#c:ingots/steel`, `#c:plates/steel` |
| superbwarfare | alloyed | 58 | `#c:ingots/steel`, `#c:plates/steel` |
| create | createdeco | 55 | `#c:plates/andesite_alloy`, `createdeco:black_placard`, `createdeco:blue_placard`, `createdeco:brown_placard` |
| exile_core | brewery | 48 | `brewery:beer_barley`, `brewery:beer_haley`, `brewery:beer_hops`, `brewery:beer_nettle` |
| createcasing | createdeco | 47 | `#c:plates/andesite_alloy` |
| kaleidoscope_cookery | farm_and_charm | 40 | `#c:crops/lettuce` |
| botania | mysticalagriculture | 38 | `mysticalagriculture:elementium_essence`, `mysticalagriculture:manasteel_essence`, `mysticalagriculture:mystical_flower_essence`, `mysticalagriculture:terrasteel_essence` |
| createframed | alexscaves | 32 | `alexscaves:radon_lamp_black`, `alexscaves:radon_lamp_blue`, `alexscaves:radon_lamp_brown`, `alexscaves:radon_lamp_cyan` |
| exile_core | farm_and_charm | 32 | `#c:butter`, `farm_and_charm:wild_nettle`, `farm_and_charm:yeast` |
| furniture | meadow | 30 | `meadow:chambray_wool`, `meadow:jacquard_wool`, `meadow:linen`, `meadow:pine_planks` |
| farmersdelight | delightfulcreators | 28 | `delightfulcreators:incomplete_apple_pie`, `delightfulcreators:incomplete_bacon_and_eggs`, `delightfulcreators:incomplete_bacon_sandwich`, `delightfulcreators:incomplete_chicken_sandwich` |
| create | deeperdarker | 24 | `deeperdarker:gloomslate_copper_ore`, `deeperdarker:gloomslate_gold_ore`, `deeperdarker:gloomslate_iron_ore`, `deeperdarker:sculk_stone_copper_ore` |
| mcwholidays | alpinewhispers | 22 | `alpinewhispers:garland` |
| createdeco | createcasing | 22 | `#c:plates/industrial_iron` |
| createdeco | chemlib | 22 | `#c:plates/zinc` |
| everycomp | bloomingnature | 22 | `bloomingnature:aspen_planks`, `bloomingnature:baobab_planks`, `bloomingnature:cactus_planks`, `bloomingnature:chestnut_planks` |
| rocketnautics | chemlib | 21 | `#c:ingots/titanium`, `#c:plates/aluminum`, `#c:plates/nickel`, `#c:plates/titanium` |
| wok_and_bowl | farmersdelight | 20 | `farmersdelight:bacon`, `farmersdelight:minced_beef`, `farmersdelight:onion`, `farmersdelight:raw_pasta` |
| ae2 | mysticalagriculture | 18 | `mysticalagriculture:certus_quartz_essence`, `mysticalagriculture:fluix_essence`, `mysticalagriculture:sky_stone_essence` |
| light_bulb_addon_create_crafts_and__addions | alloyed | 16 | `#c:plates/steel` |
| furniture | alpinewhispers | 16 | `alpinewhispers:arolla_pine_planks`, `alpinewhispers:arolla_pine_slab`, `alpinewhispers:homespun_wool` |
| furniture | beachparty | 16 | `beachparty:palm_planks`, `beachparty:palm_slab` |
| aether | ascended_quark | 16 | `ascended_quark:aerogel_vertical_slab`, `ascended_quark:angelic_vertical_slab`, `ascended_quark:hellfire_vertical_slab`, `ascended_quark:holystone_brick_vertical_slab` |
| tconstruct | create | 16 | `#c:dusts/obsidian`, `#c:nuggets/copper`, `create:honey_bucket`, `create:mechanical_piston` |
| alexscaves | createframed | 16 | `createframed:framed_radon_lamp_black`, `createframed:framed_radon_lamp_blue`, `createframed:framed_radon_lamp_brown`, `createframed:framed_radon_lamp_cyan` |
| dndesires | createdieselgenerators | 16 | `createdieselgenerators:asphalt_block` |
| create | createframed | 14 | `#createframed:dyed_bound_cardboard_blocks`, `#createframed:dyed_cardboard_blocks`, `#createframed:horizontal_stained_framed_glass`, `#createframed:stained_framed_glass` |
| hearth_and_timber | alpinewhispers | 14 | `alpinewhispers:arolla_pine_planks`, `alpinewhispers:arolla_pine_slab`, `alpinewhispers:stripped_arolla_pine_log` |
| hearth_and_timber | beachparty | 14 | `beachparty:palm_planks`, `beachparty:palm_slab`, `beachparty:stripped_palm_log` |
| tconstruct | mysticalagriculture | 14 | `mysticalagriculture:amethyst_bronze_essence`, `mysticalagriculture:cobalt_essence`, `mysticalagriculture:hepatizon_essence`, `mysticalagriculture:manyullyn_essence` |
| candlelight | farm_and_charm | 14 | `#farm_and_charm:butter`, `#farm_and_charm:strawberry`, `farm_and_charm:lamb_ham` |
| mcwholidays | supplementaries | 14 | `supplementaries:present_blue`, `supplementaries:present_cyan`, `supplementaries:present_green`, `supplementaries:present_magenta` |
| superbwarfare | chemlib | 14 | `#c:dusts/iron`, `#c:dusts/tungsten`, `#c:ingots/lead`, `#c:ingots/tungsten` |
| spawn | farmersdelight | 14 | `#c:crops/onion`, `#c:crops/tomato`, `#c:foods/cabbage`, `farmersdelight:cooked_rice` |
| pantographsandwires | createaddition | 14 | `#c:rods/iron`, `#c:wires/copper` |
| culturaldelights | farm_and_charm | 14 | `#c:butter`, `#c:crops/corn`, `#culturaldelights:corn_kernels` |
| everycomp | goety | 14 | `goety:chorus_planks`, `goety:corrupt_chorus_planks`, `goety:haunted_planks`, `goety:marsh_planks` |
| create | mysticalagriculture | 12 | `mysticalagriculture:chromatic_compound_essence`, `mysticalagriculture:copper_essence`, `mysticalagriculture:gold_essence`, `mysticalagriculture:iron_essence` |
| create | dndecor | 12 | `#c:create/dyed_display_boards`, `#c:create/dyed_flywheels`, `dndecor:black_cogwheel`, `dndecor:black_display_board` |
| tfmg | alloyed | 12 | `#c:ingots/steel`, `#c:nuggets/steel` |
| goety | create | 12 | `create:deployer`, `create:mechanical_piston` |
| hearth_and_timber | meadow | 12 | `meadow:pine_planks`, `meadow:pine_slab` |
| mysticalagriculture | alloyed | 12 | `#c:ingots/steel` |
| undergarden | mysticalagriculture | 12 | `mysticalagriculture:cloggrum_essence`, `mysticalagriculture:forgotten_metal_essence`, `mysticalagriculture:froststeel_essence`, `mysticalagriculture:regalium_essence` |
| create | oritech | 10 | `#c:ores/nickel`, `#c:ores/uranium`, `#c:raw_materials/nickel`, `#c:raw_materials/platinum` |
| immersive_melodies | alloyed | 10 | `#c:ingots/steel` |
| createbigcannons | tfmg | 10 | `#c:ingots/cast_iron` |
| aether | mysticalagriculture | 10 | `mysticalagriculture:ambrosium_essence`, `mysticalagriculture:golden_amber_essence`, `mysticalagriculture:gravitite_essence`, `mysticalagriculture:icestone_essence` |
| alexscaves | oritech | 10 | `#c:plates/plastic`, `#c:raw_materials/uranium` |
| exile_core | create | 10 | `#c:ingots/brass`, `#c:plates/iron`, `create:andesite_casing`, `create:brass_casing` |
| weather2 | create | 10 | `#c:ingots/brass`, `#c:plates/copper`, `#c:plates/iron`, `create:electron_tube` |
| farmersdelight | create | 10 | `#c:foods/dough`, `create:dough`, `create:wheat_flour` |
| createaddition | chemlib | 9 | `#c:ingots/silver`, `#c:plates/lead`, `#c:plates/zinc` |
| create | simulated | 8 | `simulated:incomplete_engine_assembly`, `simulated:incomplete_gyroscopic_mechanism`, `simulated:white_symmetric_sail` |
| wok_and_bowl | create | 8 | `create:dough` |
| create_new_age | create | 8 | `#c:plates/copper`, `create:fluid_pipe` |
| create_new_age | chemlib | 8 | `#c:ingots/nickel`, `#c:plates/nickel` |
| tconstruct | alloyed | 8 | `#c:ingots/steel` |
| meadow | garnished | 8 | `#c:cheese` |
| meadow | chemlib | 8 | `#c:salts` |
| twilightforest | mysticalagriculture | 8 | `mysticalagriculture:fiery_ingot_essence`, `mysticalagriculture:ironwood_essence`, `mysticalagriculture:knightmetal_essence`, `mysticalagriculture:steeleaf_essence` |
| alexscaves | chemlib | 8 | `#c:dusts/sulfur`, `#c:plates/silver`, `#c:storage_blocks/uranium` |
| mysticalagriculture | ae2 | 8 | `#c:gems/certus_quartz`, `#c:gems/fluix` |
| oritech | tfmg | 8 | `tfmg:fireproof_bricks` |
| extendedae | garnished | 8 | `#c:dusts/ender_pearl` |
| everycomp | tconstruct | 8 | `tconstruct:bloodshroom_planks`, `tconstruct:enderbark_planks`, `tconstruct:greenheart_planks`, `tconstruct:skyroot_planks` |
| dndecor | tconstruct | 7 | `#minecraft:axes` |
| immersive_melodies | create | 6 | `#c:ingots/brass`, `#c:plates/brass`, `#c:storage_blocks/brass` |
| wok_and_bowl | farm_and_charm | 6 | `farm_and_charm:lettuce`, `farm_and_charm:yeast` |
| naturalist | amcdelight | 6 | `amcdelight:blubber`, `amcdelight:game_cut`, `amcdelight:predator_cut` |
| bakery | create | 6 | `create:wheat_flour` |
| brewery | farmersdelight | 6 | `#farm_and_charm:tomato`, `farmersdelight:chicken_cuts`, `farmersdelight:minced_beef` |
| exile_tinkers | deeperdarker | 6 | `deeperdarker:blooming_stem`, `deeperdarker:echo_log`, `deeperdarker:echo_wood` |
| seeddelight | expandeddelight | 6 | `#c:foods/milk` |
| exile_core | exile_wilderness | 6 | `#exile_wilderness:redwood_logs`, `exile_wilderness:redwood_planks`, `exile_wilderness:withy` |
| exile_core | alloyed | 6 | `#c:ingots/steel`, `#c:plates/bronze` |
| superbwarfare | createbigcannons | 6 | `#createbigcannons:big_cannon_propellant_bags`, `createbigcannons:ap_shot`, `createbigcannons:autocannon_cartridge`, `createbigcannons:he_shell` |
| legendary_monsters | chemlib | 6 | `#c:ingots/nickel` |
| cgs | alloyed | 6 | `#c:nuggets/steel` |
| supplementaries | create | 6 | `#c:foods/dough`, `#c:nuggets/copper`, `create:cardboard` |
| culturaldelights | expandeddelight | 6 | `#c:dusts/cinnamon` |
| everycomp | quark | 6 | `quark:ancient_planks`, `quark:azalea_planks`, `quark:blossom_planks` |
| create | ae2 | 5 | `#c:gems/certus_quartz` |
| create | create_confectionery | 5 | `create_confectionery:chocolate_bricks`, `create_confectionery:chocolate_bricks_slab`, `create_confectionery:chocolate_bricks_stairs` |
| create | chemlib | 4 | `#c:ingots/lead` |
| create | ars_nouveau | 4 | `ars_nouveau:fire_essence` |
| enderio | create | 4 | `#c:dusts/obsidian` |
| petrolsparts | gnkinetics | 4 | `gnkinetics:shaftless_cogwheel`, `gnkinetics:shaftless_large_cogwheel` |
| ars_nouveau | tconstruct | 4 | `#c:ingots/cobalt` |
| light_bulb_addon_create_crafts_and__addions | createdieselgenerators | 4 | `createdieselgenerators:asphalt_block` |
| chemlib | expandeddelight | 4 | `expandeddelight:salt_rock` |
| irons_artifice | alloyed | 4 | `#c:ingots/steel` |
| irons_artifice | chemlib | 4 | `#c:ingots/lead` |
| amcdelight | naturalist | 4 | `naturalist:fat` |
| naturalist | accdelight | 4 | `accdelight:gloom_cut`, `accdelight:vesper_strips` |
| brewery | garnished | 4 | `#farm_and_charm:flour` |
| rocketnautics | ae2 | 4 | `#c:silicon` |
| aeronautics | alloyed | 4 | `#c:plates/steel` |
| offroad | alloyed | 4 | `#c:plates/steel` |
| simulated | chemlib | 4 | `#c:plates/silver` |
| create_dragons_plus | create | 4 | `create:copper_sheet`, `create:item_drain` |
| quark | supplementaries | 4 | `supplementaries:feather_block`, `supplementaries:soap` |
| alexscaves | mysticalagriculture | 4 | `mysticalagriculture:azure_neodymium_essence`, `mysticalagriculture:scarlet_neodymium_essence` |
| exile_core | oritech | 4 | `#c:ingots/prometheum`, `oritech:machine_core_1`, `oritech:motor`, `oritech:processing_unit` |
| exile_core | enderio | 4 | `enderio:conduit_binder` |
| exile_core | culturaldelights | 4 | `culturaldelights:agave`, `culturaldelights:mint` |
| exile_core | expandeddelight | 4 | `#c:dusts/cinnamon` |
| alloyed | tconstruct | 4 | `#tconstruct:casts/multi_use/ingot`, `#tconstruct:casts/multi_use/nugget`, `#tconstruct:casts/single_use/ingot`, `#tconstruct:casts/single_use/nugget` |
| botania | alloyed | 4 | `#c:ingots/steel`, `#c:storage_blocks/steel` |
| accdelight | naturalist | 4 | `naturalist:fat` |
| accdelight | chemlib | 4 | `#c:dusts/sulfur`, `#c:nuggets/uranium` |
| mysticalagriculture | chemlib | 4 | `#c:ingots/platinum` |
| ae2 | garnished | 4 | `#c:dusts/ender_pearl` |
| mcwholidays | chipped | 4 | `chipped:orange_oak_leaves`, `chipped:red_oak_leaves` |
| complicated_bees | tconstruct | 4 | `#c:ingots/amethyst_bronze`, `#c:ingots/cobalt` |
| legendary_monsters | createaddition | 4 | `#c:ingots/electrum` |
| extendedae | chemlib | 4 | `#c:ingots/platinum` |
| create_connected | chemlib | 4 | `#c:ingots/lead` |
| pantographsandwires | chemlib | 4 | `#c:ingots/nickel` |
| garnished | expandeddelight | 4 | `expandeddelight:peanut` |
| dndesires | alloyed | 4 | `#c:plates/bronze` |
| celestech | tfmg | 4 | `tfmg:fireproof_bricks` |
| irons_spellbooks | createaddition | 4 | `#c:ingots/electrum` |
| expandeddelight | create | 4 | `#c:foods/dough` |
| expandeddelight | chemlib | 4 | `#c:dusts/salt` |
| everycomp | alexscaves | 4 | `alexscaves:pewen_planks`, `alexscaves:thornwood_planks` |
| everycomp | botania | 4 | `botania:dreamwood_planks`, `botania:livingwood_planks` |
| everycomp | garnished | 4 | `garnished:nut_planks`, `garnished:sepia_planks` |
| everycomp | spawn | 4 | `spawn:date_planks`, `spawn:rotten_planks` |
| chemlib | supplementaries | 3 | `#c:dusts/ash` |
| cgs | chemlib | 3 | `#c:nuggets/lead` |
| irons_spellbooks | tconstruct | 3 | `#c:ingots/cobalt` |
