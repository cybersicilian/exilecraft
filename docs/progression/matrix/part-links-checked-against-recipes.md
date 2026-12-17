# The compatibility matrix: Part links checked against recipes

_A part of [matrix.md](../matrix.md), split there to stay under the size limit._

## Part links checked against recipes

| | Consumer | Supplier | What | Recipes |
| --- | --- | --- | --- | --- |
| MISSING | `complicated_bees:apiary` | `chemlib:elements` | silver (stand-in for the Royal Comb) | no recipe of the consumer takes a part of the supplier |
| MISSING | `complicated_bees:mellarium` | `alloyed:alloys` | bronze plates | no recipe of the consumer takes a part of the supplier |
| MISSING | `createaddition:power` | `alexscaves:tech` | scarlet and azure neodymium ingots: the magnets of the alternator and electric motor (material roles C6, #404) | createaddition:mechanical_crafting/alternator |
| MISSING | `garnished:kitchen` | `chemlib:elements` | salt (#c:dusts/sodium_chloride) | no recipe of the consumer takes a part of the supplier |
| MISSING | `garnished:kitchen` | `expandeddelight:crops` | peanuts, garnished and in the shining dish | no recipe of the consumer takes a part of the supplier |
| OK | `accdelight:dishes` | `naturalist:animals` | fat in the confit and jerky | 2 recipes, e.g. `naturalist:fat` |
| OK | `ae2:certus` | `mysticalagriculture:resource_crops` | certus, fluix and sky stone grow as resource crops | 9 recipes, e.g. `mysticalagriculture:certus_quartz_essence`, `mysticalagriculture:fluix_essence`, `mysticalagriculture:sky_stone_essence` |
| OK | `ae2:certus` | `oritech:machines` | the charger charges by induction through an Oritech coil (weave) | `ae2:network/blocks/crystal_processing_charger` (Act 7 into Act 7) |
| OK | `ae2:network` | `create:processing` | the inscriber is a Create mechanical press (weave) | `ae2:network/blocks/inscribers` (Act 1 into Act 7) |
| OK | `ae2:network` | `createaddition:power` | the energy acceptor buffers in a Crafts & Additions capacitor (weave) | `ae2:network/blocks/energy_energy_acceptor` (Act 3 into Act 7) |
| OK | `ae2:network` | `extendedae:addons` | ExtendedAE's quartz blend is the one silicon recipe | `extendedae:blasting/quartz_blend` (Act 7 into Act 7) |
| OK | `ae2:spatial` | `celestech:stellar` | the quantum ring entangles through a CelesTech quantum circuit (weave, #759) | `ae2:network/blocks/quantum_ring` (Act 9 into Act 9) |
| OK | `ae2:spatial` | `oritech:atomic` | prometheum in the quantum ring, spatial IO port and wireless receiver | `ae2:network/blocks/quantum_ring` (Act 9 into Act 9) |
| OK | `ae2wtlib:wireless` | `ae2:network` | terminals, energy cells and processors | 5 recipes, e.g. `ae2:advanced_card`, `ae2:annihilation_plane`, `ae2:energy_cell` |
| OK | `ae2wtlib:wireless` | `ae2:spatial` | the wireless receiver; the quantum ring for the bridge card | `ae2wtlib:pattern_access/wireless_pattern_access_terminal` (Act 9 into Act 9) |
| OK | `aeronautics:airships` | `create:processing` | crushing and mixing the blend | 10 recipes, e.g. `#c:plates/brass`, `create:andesite_alloy`, `create:brass_casing` |
| OK | `aeronautics:propellers` | `create:kinetics` | Create's propeller and shafts | `aeronautics:andesite_propeller` (Act 1 into Act 3) |
| OK | `aeronautics:smart_propellers` | `simulated:autopilot` | the gyroscopic mechanism | `aeronautics:gyroscopic_propeller_bearing` (Act 5 into Act 5) |
| OK | `aether:blocks` | `ascended_quark:blocks` | its vertical slabs turn back into the Aether's slabs | 8 recipes, e.g. `ascended_quark:aerogel_vertical_slab`, `ascended_quark:angelic_vertical_slab`, `ascended_quark:hellfire_vertical_slab` |
| OK | `aether:materials` | `mysticalagriculture:resource_crops` | ambrosium, zanite, golden amber, icestone and gravitite grow as resource crops (Act 8) | 5 recipes, e.g. `mysticalagriculture:ambrosium_essence`, `mysticalagriculture:golden_amber_essence`, `mysticalagriculture:gravitite_essence` |
| OK | `alexscaves:tech` | `mysticalagriculture:resource_crops` | scarlet and azure neodymium grow as resource crops (Act 7) | 2 recipes, e.g. `mysticalagriculture:azure_neodymium_essence`, `mysticalagriculture:scarlet_neodymium_essence` |
| OK | `alexsmobs:creatures` | `tconstruct:tools` | its recipes that asked for a vanilla fishing rod or helmet take the Tinkers build | 1 recipes, e.g. `tconstruct:travelers_helmet` |
| OK | `alloyed:alloys` | `chemlib:elements` | tin for bronze | `alloyed:mixing/bronze_ingot` (Act 1 into Act 3) |
| OK | `alloyed:alloys` | `tconstruct:foundry` | molten steel alloyed in the foundry is cast into ingots and nuggets on the casting table | 4 recipes, e.g. `#tconstruct:casts/multi_use/ingot`, `#tconstruct:casts/multi_use/nugget`, `#tconstruct:casts/single_use/ingot` |
| OK | `amcdelight:dishes` | `naturalist:animals` | fat in the confit and jerky | 2 recipes, e.g. `naturalist:fat` |
| OK | `apotheosis:affixes` | `tconstruct:tools` | the salvaging table takes a Tinkers pick head and small axe head | 1 recipes, e.g. `tconstruct:pick_head`, `tconstruct:small_axe_head` |
| OK | `apotheosis:gems` | `tconstruct:tools` | the gem cutting table takes a kama (was shears) | 1 recipes, e.g. `tconstruct:pick_head`, `tconstruct:small_axe_head` |
| OK | `ars_additions:ender_jar` | `ars_nouveau:source` | a Source jar is its base | 10 recipes, e.g. `#c:gems/source`, `ars_nouveau:purple_archwood_log`, `ars_nouveau:smooth_sourcestone` |
| OK | `ars_nouveau:glyphs` | `create:contraptions` | glyphs are built from Create parts: mechanical piston (Gust), deployer (Place Block), funnel (Toss), content observer (item detector) | `ars_nouveau:glyph_place_block` (Act 1 into Act 3) |
| OK | `ars_nouveau:rituals` | `tconstruct:tools` | a Tinkers pick head in the burrowing tablet and a small blade in the harvest tablet; cobalt in the ritual brazier | 5 recipes, e.g. `#c:ingots/cobalt`, `tconstruct:pick_head`, `tconstruct:small_blade` |
| OK | `autumnity:pumpkins` | `minecraft:redstone` | a redstone torch (Act 1) | 16 recipes, e.g. `minecraft:book`, `minecraft:bowl`, `minecraft:carved_pumpkin` |
| OK | `bellsandwhistles:train_dressing` | `create:processing` | brass and andesite alloy | 28 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/brass`, `create:andesite_alloy` |
| OK | `botania:mana` | `create:contraptions` | the spreader turntable turns on a sticky mechanical piston | `botania:spreader_turntable` (Act 1 into Act 3) |
| OK | `botania:materials` | `mysticalagriculture:resource_crops` | manasteel, elementium and terrasteel grow as resource crops, mystical flower grist makes the sixteen flowers, and Gaia spirit grist makes life essence (Acts 7-10) | 20 recipes, e.g. `mysticalagriculture:elementium_essence`, `mysticalagriculture:gaia_spirit_essence`, `mysticalagriculture:manasteel_essence` |
| OK | `brewinandchewin:keg` | `farmersdelight:crops` | crops and mushrooms as ingredients | 12 recipes, e.g. `#c:crops/tomato`, `#c:foods/cabbage`, `#c:foods/onion` |
| OK | `cccbridge:bridge` | `create:logistics` | the display sources the Target block reads | 2 recipes, e.g. `create:brass_hand`, `create:display_link` |
| OK | `celestech:implants` | `chemlib:elements` | iridium plates in the upper implant tables | `celestech:mesa/mesa_implantes_4` (Act 9 into Act 9) |
| OK | `celestech:implants` | `oritech:atomic` | overcharged crystal, superconductor, platinum gem and duratium in tier I (pacing move implants-tier-1) | 103 recipes, e.g. `#c:plates/plastic`, `oritech:motor`, `oritech:overcharged_crystal` |
| OK | `celestech:implants` | `oritech:reactor` | uranium pellets in tier I | 103 recipes, e.g. `#c:plates/plastic`, `oritech:motor`, `oritech:overcharged_crystal` |
| OK | `celestech:refining` | `create:kinetics` | a mechanical piston in the rolling mill and the resonant pulverizer | `celestech:mesa/compresor` (Act 0 into Act 8) |
| OK | `celestech:refining` | `rocketnautics:titanium_ore` | raw titanium crushes to ilmenite dust (weave) | `celestech:crushing/raw_titanium` (Act 8 into Act 8) |
| OK | `celestech:refining` | `tfmg:industry` | fireproof bricks line the plasma arc furnace (weave) | `celestech:mesa/horno_arco` (Act 1 into Act 9) |
| OK | `celestech:space` | `ae2:network` | and is driven by an AE2 engineering processor (weave) | `celestech:mesa/ensamblador_fabricador` (Act 7 into Act 8) |
| OK | `celestech:space` | `oritech:machines` | the structure assembler runs on an Oritech motor (weave) | `celestech:mesa/ensamblador_fabricador` (Act 7 into Act 8) |
| OK | `cgs:heavy_guns` | `create:processing` | precision mechanisms and pressed sheets | 14 recipes, e.g. `#c:plates/brass`, `#create:toolboxes`, `create:andesite_alloy` |
| OK | `chemlib:elements` | `expandeddelight:salt` | rock salt cut into sodium chloride on the cutting board | 2 recipes, e.g. `expandeddelight:salt_rock` |
| OK | `clay:warband` | `irons_spellbooks:scribing` | common ink writes the word on the clay | 13 recipes, e.g. `irons_spellbooks:common_ink` |
| OK | `complicated_bees:apiary` | `create:processing` | brass for the analyzer | 4 recipes, e.g. `#c:ingots/brass`, `#c:plates/brass` |
| OK | `computercraft:colour` | `create:processing` | a precision mechanism | 13 recipes, e.g. `#c:plates/brass`, `create:electron_tube`, `create:precision_mechanism` |
| OK | `computercraft:computers` | `create:processing` | an electron tube for the logic | 13 recipes, e.g. `#c:plates/brass`, `create:electron_tube`, `create:precision_mechanism` |
| OK | `crabbersdelight:crab_trap` | `farmersdelight:kitchen` | a safety net in the trap | 10 recipes, e.g. `#c:foods/cooked_rice`, `#c:foods/onion`, `#c:foods/tomato` |
| OK | `create:contraptions` | `simulated:vehicles` | a symmetric sail turns back into a Create sail | 7 recipes, e.g. `simulated:incomplete_engine_assembly`, `simulated:incomplete_gyroscopic_mechanism`, `simulated:white_symmetric_sail` |
| OK | `create:food` | `create_confectionery:decor` | chocolate bricks melt back into chocolate | 4 recipes, e.g. `create_confectionery:chocolate_bricks`, `create_confectionery:chocolate_bricks_slab`, `create_confectionery:chocolate_bricks_stairs` |
| OK | `create:palette` | `createframed:framed_glass_and_cardboard` | dyed cardboard and stained framed glass wash back to Create's plain ones | 12 recipes, e.g. `#createframed:dyed_bound_cardboard_blocks`, `#createframed:dyed_cardboard_blocks`, `#createframed:horizontal_stained_framed_glass` |
| OK | `create:palette` | `dndecor:palette` | dyed cogwheels, flywheels and display boards wash back to Create's; its plating, ornate glass and containers cut back to Create's blocks | 9 recipes, e.g. `#c:create/dyed_display_boards`, `#c:create/dyed_flywheels`, `dndecor:black_cogwheel` |
| OK | `create:palette` | `mysticalagriculture:resource_crops` | asurine, crimsite, ochrum, veridium and limestone grown from stone and metal grist (Act 7) | 6 recipes, e.g. `mysticalagriculture:chromatic_compound_essence`, `mysticalagriculture:copper_essence`, `mysticalagriculture:gold_essence` |
| OK | `create:processing` | `tfmg:industry` | TFMG lead and nickel ores crushed into Create's crushed ores | `create:crushing/lead_ore` (Act 2 into Act 2) |
| OK | `create_confectionery:chocolate` | `create:processing` | bar of chocolate, wheat and cinder flour | 4 recipes, e.g. `create:bar_of_chocolate`, `create:cinder_flour`, `create:wheat_flour` |
| OK | `create_confectionery:chocolate` | `farmersdelight:kitchen` | hot cocoa | `create_confectionery:soothing_hot_chocolate_recipe` (Act 1 into Act 3) |
| OK | `create_connected:controls` | `create:processing` | electron tube and golden sheet in the control chip | `create_connected:sequenced_assembly/control_chip` (Act 2 into Act 2) |
| OK | `create_connected:kinetics` | `create:kinetics` | Create shafts, cogs and casing | 30 recipes, e.g. `create:andesite_casing`, `create:blaze_cake`, `create:brass_casing` |
| OK | `create_connected:storage` | `create:kinetics` | Create casing and parts | 30 recipes, e.g. `create:andesite_casing`, `create:blaze_cake`, `create:brass_casing` |
| OK | `create_dragons_plus:fan_types` | `create:fluids` | an item drain in the fluid hatch; copper sheet in the fragile tank | 2 recipes, e.g. `create:copper_sheet`, `create:item_drain` |
| OK | `create_enchantment_industry:enchanting` | `apotheosis:affixes` | Apotheosis materials and gem dust in the gem cutter, essences and affix templates | 7 recipes, e.g. `apotheosis:common_material`, `apotheosis:epic_material`, `apotheosis:gem_dust` |
| OK | `create_enchantment_industry:enchanting` | `apothic_enchanting:enchanting` | pearl endshelf, infused breath and ender lead | 6 recipes, e.g. `apothic_enchanting:ender_lead`, `apothic_enchanting:infused_breath`, `apothic_enchanting:pearl_endshelf` |
| OK | `create_enchantment_industry:enchanting` | `create:processing` | brass sheets, brass casing and andesite alloy in every machine | 14 recipes, e.g. `#c:ingots/brass`, `#c:plates/brass`, `create:andesite_alloy` |
| OK | `create_enchantment_industry:enchanting` | `create_dragons_plus:fan_types` | the blaze enchanter and forger take Dragons Plus' blaze upgrade template | `create_enchantment_industry:smithing/blaze_enchanter` (Act 4 into Act 4) |
| OK | `create_enchantment_industry:printer` | `create:processing` | brass sheet and a spout | 14 recipes, e.g. `#c:ingots/brass`, `#c:plates/brass`, `create:andesite_alloy` |
| OK | `create_hypertube:tubes` | `create:processing` | brass sheets and precision mechanisms | 10 recipes, e.g. `create:andesite_alloy`, `create:brass_hand`, `create:brass_sheet` |
| OK | `create_jetpack:jetpack` | `create:fluids` | a Create fluid tank | 1 recipes, e.g. `create:chute`, `create:fluid_tank`, `create:precision_mechanism` |
| OK | `create_jetpack:jetpack` | `create:kinetics` | a propeller and a shaft | 1 recipes, e.g. `create:chute`, `create:fluid_tank`, `create:precision_mechanism` |
| OK | `create_mechanical_extruder:extruder` | `create:kinetics` | an andesite casing and shaft (brass casing for the brass extruder) | `create_mechanical_extruder:crafting/mechanical_extruder` (Act 0 into Act 7) |
| OK | `create_mobile_packages:robo_bees` | `create:packages` | a packager in the mobile packager | `create_mobile_packages:mobile_packager` (Act 4 into Act 4) |
| OK | `create_mobile_packages:robo_bees` | `create:vaults` | an item vault in each robo bee | `create_mobile_packages:robo_bee` (Act 3 into Act 4) |
| OK | `create_pattern_schematics:patterns` | `create:processing` | an iron sheet in the empty pattern schematic | `create_pattern_schematics:pattern_schematic` (Act 1 into Act 1) |
| OK | `create_things_and_misc:access` | `create:processing` | a copper sheet in each card | `create_things_and_misc:card_craft` (Act 1 into Act 1) |
| OK | `create_things_and_misc:decor` | `create:kinetics` | andesite casing in the casing trapdoors | `create_things_and_misc:new_trapdoor_andesite` (Act 0 into Act 4) |
| OK | `create_things_and_misc:radar` | `create:processing` | a display board and an electron tube | 23 recipes, e.g. `#c:plates/brass`, `#c:plates/gold`, `create:andesite_casing` |
| OK | `create_things_and_misc:sculk_gadgets` | `create:processing` | cogwheels in the vibration mechanism | `create_things_and_misc:vibration_mecanism_craft` (Act 0 into Act 6) |
| OK | `create_things_and_misc:sprinkler` | `create:fluids` | a fluid tank in the sprinkler | `create_things_and_misc:sprinkler_craft` (Act 1 into Act 1) |
| OK | `create_train_parts:train_parts` | `create:kinetics` | andesite, brass, copper and railway casings | 20 recipes, e.g. `create:andesite_casing`, `create:belt_connector`, `create:brass_casing` |
| OK | `createaddition:cakes` | `create:food` | Create dough in the cake base | `createaddition:compacting/cake_base` (Act 0 into Act 1) |
| OK | `createaddition:power` | `create:kinetics` | andesite alloy in the alternator | `createaddition:mechanical_crafting/alternator` (Act 0 into Act 3) |
| OK | `createaddition:rolling` | `create:kinetics` | andesite alloy and a shaft in the rolling mill | `createaddition:crafting/rolling_mill` (Act 0 into Act 1) |
| OK | `createarscompact:sorcerer_burner` | `ars_nouveau:apparatus` | the source tube is made at the enchanting apparatus | 8 recipes, e.g. `#c:gems/source`, `ars_nouveau:fire_essence`, `ars_nouveau:sourcestone` |
| OK | `createarscompact:sorcerer_burner` | `create:processing` | a precision mechanism and electron tube in the engine and tubes | 8 recipes, e.g. `#c:ingots/brass`, `#c:plates/brass`, `create:electron_tube` |
| OK | `createbigcannons:artillery` | `create:kinetics` | andesite casing, shafts and a blaze burner | 32 recipes, e.g. `#c:plates/brass`, `#c:plates/gold`, `create:andesite_alloy` |
| OK | `createbigcannons:munitions` | `create:processing` | brass and the millstone's nitropowder | 32 recipes, e.g. `#c:plates/brass`, `#c:plates/gold`, `create:andesite_alloy` |
| OK | `createcafe:drinks` | `create:processing` | wheat flour, milling, mixing | 6 recipes, e.g. `#c:flours/wheat`, `create:polished_cut_diorite_slab`, `create:polished_cut_limestone_slab` |
| OK | `createcasing:encased` | `create:kinetics` | Create gearboxes, shafts and cogs | `createcasing:crafting/configurable_gearbox` (Act 0 into Act 1) |
| OK | `createcobblestone:generator` | `create:contraptions` | a mechanical drill in the generator | `createcobblestone:mechanical_generator` (Act 1 into Act 2) |
| OK | `createdeco:metal_decor` | `create:kinetics` | andesite alloy, brass and metal sheets | 104 recipes, e.g. `#c:ingots/andesite_alloy`, `#c:ingots/brass`, `#c:ingots/zinc` |
| OK | `createdeco:shipping_containers` | `create:logistics` | a Create item vault (Act 3) | 104 recipes, e.g. `#c:ingots/andesite_alloy`, `#c:ingots/brass`, `#c:ingots/zinc` |
| OK | `createdieselgenerators:asphalt` | `oritech:oil` | heavy oil from the refinery | `createdieselgenerators:crafting/asphalt_block` (Act 7 into Act 7) |
| OK | `createdieselgenerators:burner` | `create:burner` | an empty blaze burner in the liquid burner | `createdieselgenerators:crafting/burner` (Act 1 into Act 3) |
| OK | `createdieselgenerators:burner` | `tfmg:industry` | a fireproof brick and a cast-iron body in the liquid-fuel burner | 6 recipes, e.g. `#c:plates/cast_iron`, `tfmg:fireproof_brick` |
| OK | `createdieselgenerators:engines` | `create:fluids` | a Create fluid tank in the engine | `createdieselgenerators:crafting/diesel_engine` (Act 1 into Act 7) |
| OK | `createdieselgenerators:fuels` | `create:kinetics` | andesite alloy in the basin lid | `createdieselgenerators:crafting/basin_lid` (Act 0 into Act 2) |
| OK | `createdieselgenerators:fuels` | `garnished:nuts` | peanuts pressed into plant oil (a second input from Act 3; seeds give it at Act 1) | 1 recipes, e.g. `garnished:garnish_powder`, `garnished:peanut` |
| OK | `createframed:framed_glass_and_cardboard` | `create:processing` | Create's framed glass, cardboard and pulp | 228 recipes, e.g. `create:bound_cardboard_block`, `create:cardboard`, `create:cardboard_block` |
| OK | `creategbd:turrets` | `create:kinetics` | a shaft | 2 recipes, e.g. `create:shaft`, `create:zinc_nugget` |
| OK | `creategoggles:goggles` | `create:processing` | Create's goggles and brass sheets | 1 recipes, e.g. `#c:plates/brass`, `create:goggles` |
| OK | `createhorsepower:horse_crank` | `create:kinetics` | a cogwheel in the crank | `createhorsepower:horse_crank` (Act 0 into Act 1) |
| OK | `createpropulsion:cockpit` | `simulated:sensors` | an optical sensor in the lidar; Simulated's gyroscopic mechanism and redstone magnets in the vectoring and ion thrusters | 9 recipes, e.g. `simulated:gyroscopic_mechanism`, `simulated:optical_sensor`, `simulated:redstone_magnet` |
| OK | `createrailwaysnavigator:navigator` | `create:trains` | railway casing, display board, precision mechanism | 5 recipes, e.g. `#c:ingots/zinc`, `#c:plates/obsidian`, `create:andesite_alloy` |
| OK | `culturaldelights:kitchen` | `expandeddelight:pantry` | the cask's cheese in crackers, chips and wraps (one cheese maker, #1384) | 3 recipes, e.g. `#c:dusts/cinnamon` |
| OK | `delightfulcreators:kitchen` | `create:processing` | the mixer, spout and deployer recipes | 7 recipes, e.g. `#c:foods/dough/wheat`, `create:andesite_casing`, `create:shaft` |
| OK | `delightfulcreators:kitchen` | `farmersdelight:kitchen` | the dishes and intermediates it automates | 110 recipes, e.g. `#c:crops/onion`, `#c:crops/tomato`, `#c:foods/cabbage` |
| OK | `dndecor:containers` | `create:logistics` | a Create item vault (Act 3) | 170 recipes, e.g. `#c:ingots/brass`, `#c:ingots/zinc`, `#c:nuggets/brass` |
| OK | `dndecor:palette` | `create:kinetics` | andesite alloy, brass and sheets | 170 recipes, e.g. `#c:ingots/brass`, `#c:ingots/zinc`, `#c:nuggets/brass` |
| OK | `dndecor:palette` | `create:kinetics` | cogwheels, flywheels, crushing wheels and millstones to dye | 170 recipes, e.g. `#c:ingots/brass`, `#c:ingots/zinc`, `#c:nuggets/brass` |
| OK | `dndesires:fan_processing` | `create:kinetics` | encased fans and casings | 11 recipes, e.g. `#c:ingots/zinc`, `#c:plates/brass`, `#c:storage_blocks/cardboard` |
| OK | `dndesires:fan_processing` | `create:processing` | andesite alloy and brass sheets | 11 recipes, e.g. `#c:ingots/zinc`, `#c:plates/brass`, `#c:storage_blocks/cardboard` |
| OK | `dndesires:industrial_blocks` | `create:kinetics` | andesite alloy, Create's asphalt mix | 11 recipes, e.g. `#c:ingots/zinc`, `#c:plates/brass`, `#c:storage_blocks/cardboard` |
| OK | `dndesires:industrial_blocks` | `createdieselgenerators:asphalt` | coloured asphalt is Diesel's asphalt block dyed in a fan's dye stream (Act 7) | 16 recipes, e.g. `createdieselgenerators:asphalt_block` |
| OK | `dndesires:machines` | `create:kinetics` | casings, gearshifts and Create machines as cores | 11 recipes, e.g. `#c:ingots/zinc`, `#c:plates/brass`, `#c:storage_blocks/cardboard` |
| OK | `dndesires:machines` | `create:processing` | precision mechanisms, brass and gold sheets | 11 recipes, e.g. `#c:ingots/zinc`, `#c:plates/brass`, `#c:storage_blocks/cardboard` |
| OK | `dndesires:stirling_engine` | `create:processing` | brass and zinc | 11 recipes, e.g. `#c:ingots/zinc`, `#c:plates/brass`, `#c:storage_blocks/cardboard` |
| OK | `everycomp:wood_sets` | `alexscaves:caves` | a drying rack in each of its woods (our recipes for Every Compat's Twilight rack) | 2 recipes, e.g. `alexscaves:pewen_planks`, `alexscaves:thornwood_planks` |
| OK | `everycomp:wood_sets` | `bloomingnature:biomes` | a drying rack in each of its woods (our recipes for Every Compat's Twilight rack) | 11 recipes, e.g. `bloomingnature:aspen_planks`, `bloomingnature:baobab_planks`, `bloomingnature:cactus_planks` |
| OK | `everycomp:wood_sets` | `botania:stones` | a drying rack in each of its woods (our recipes for Every Compat's Twilight rack) | 2 recipes, e.g. `botania:dreamwood_planks`, `botania:livingwood_planks` |
| OK | `everycomp:wood_sets` | `garnished:nuts` | a drying rack in each of its woods (our recipes for Every Compat's Twilight rack) | 2 recipes, e.g. `garnished:nut_planks`, `garnished:sepia_planks` |
| OK | `everycomp:wood_sets` | `goety:decor` | a drying rack in each of its woods (our recipes for Every Compat's Twilight rack) | 6 recipes, e.g. `goety:chorus_planks`, `goety:corrupt_chorus_planks`, `goety:haunted_planks` |
| OK | `everycomp:wood_sets` | `quark:woods` | a drying rack in each of its woods (our recipes for Every Compat's Twilight rack) | 3 recipes, e.g. `quark:ancient_planks`, `quark:azalea_planks`, `quark:blossom_planks` |
| OK | `everycomp:wood_sets` | `spawn:islands` | a drying rack in date wood and in the forests' rotten wood | 2 recipes, e.g. `spawn:date_planks`, `spawn:rotten_planks` |
| OK | `everycomp:wood_sets` | `tconstruct:slime_islands` | a drying rack in each of its woods (our recipes for Every Compat's Twilight rack) | 4 recipes, e.g. `tconstruct:bloodshroom_planks`, `tconstruct:enderbark_planks`, `tconstruct:greenheart_planks` |
| OK | `exile_core:stockpiles` | `alexscaves:caves` | pewen and thornwood crates | `exile_core:pewen_crate` (Act 2 into Act 2) |
| OK | `exile_core:stockpiles` | `bloomingnature:biomes` | a crate from each Blooming Nature wood's planks (#1025) | `exile_core:aspen_crate` (Act 0 into Act 0) |
| OK | `exile_core:stockpiles` | `botania:stones` | livingwood and dreamwood crates | `exile_core:livingwood_crate` (Act 3 into Act 3) |
| OK | `exile_core:stockpiles` | `exile_wilderness:redwoods` | redwood planks in its crate; withies weave a basket | `exile_core:redwood_crate` (Act 1 into Act 1) |
| OK | `exile_core:stockpiles` | `garnished:nuts` | nut and sepia wood crates | `exile_core:nut_crate` (Act 0 into Act 3) |
| OK | `exile_core:stockpiles` | `goety:decor` | a crate from each Goety wood's planks (Acts 5-8) | `exile_core:chorus_crate` (Act 8 into Act 8) |
| OK | `exile_core:stockpiles` | `tconstruct:slime_islands` | a crate from each slime-island wood's planks | `exile_core:greenheart_crate` (Act 0 into Act 1) |
| OK | `expandeddelight:pantry` | `farmersdelight:kitchen` | the pot and board | 10 recipes, e.g. `#c:crops/onion`, `#c:crops/tomato`, `#c:foods/pasta` |
| OK | `exposure:photography` | `create:processing` | sequenced assembly develops film faster | 1 recipes, e.g. `#c:ingots/brass` |
| OK | `extendedae:addons` | `ae2:network` | interfaces, pattern providers, cables and processors | 48 recipes, e.g. `#ae2:all_certus_quartz`, `#ae2:all_quartz_dust`, `#ae2:glass_cable` |
| OK | `extendedae:addons` | `create:kinetics` | a mechanical piston in the extended machines | 4 recipes, e.g. `create:mechanical_piston` |
| OK | `farmers_spell:gluttony` | `farmersdelight:kitchen` | the cooking pot, dough and sauces | 12 recipes, e.g. `#c:crops/onion`, `farmersdelight:apple_cider`, `farmersdelight:bone_broth` |
| OK | `farmersdelight:feasts` | `delightfulcreators:kitchen` | from Act 3 a Create line assembles the same dishes step by step (its incomplete dishes) | 28 recipes, e.g. `delightfulcreators:incomplete_apple_pie`, `delightfulcreators:incomplete_bacon_and_eggs`, `delightfulcreators:incomplete_bacon_sandwich` |
| OK | `farmersdelight:kitchen` | `dropthemeat:meat` | its raw meats cut on the board into minced beef, mutton chops, chicken cuts and bacon | 18 recipes, e.g. `dropthemeat:piglin_porkchop`, `dropthemeat:raw_allay`, `dropthemeat:raw_armadillo` |
| OK | `furniture:furniture` | `alpinewhispers:biomes` | arolla pine planks and slabs; homespun wool | 8 recipes, e.g. `alpinewhispers:arolla_pine_planks`, `alpinewhispers:arolla_pine_slab`, `alpinewhispers:homespun_wool` |
| OK | `furniture:furniture` | `beachparty:beach` | palm planks and slabs | 8 recipes, e.g. `beachparty:palm_planks`, `beachparty:palm_slab` |
| OK | `furniture:furniture` | `bloomingnature:biomes` | each Blooming Nature wood's planks and slabs make its furniture set | 88 recipes, e.g. `bloomingnature:aspen_planks`, `bloomingnature:aspen_slab`, `bloomingnature:baobab_planks` |
| OK | `furniture:furniture` | `meadow:alpine` | pine planks and slabs; Meadow's wools and linen in curtains, lamps and sofas | 15 recipes, e.g. `meadow:chambray_wool`, `meadow:jacquard_wool`, `meadow:linen` |
| OK | `garnished:kitchen` | `create:processing` | wheat and cinder flour, bar of chocolate, pulp | 38 recipes, e.g. `create:bar_of_chocolate`, `create:cardboard`, `create:cinder_flour` |
| OK | `garnished:kitchen` | `farmersdelight:kitchen` | apple cider, cooked rice | `garnished:integration/glow_ink_roll` (Act 1 into Act 3) |
| OK | `gnkinetics:gears` | `create:kinetics` | Create shafts and cogwheels | `gnkinetics:crafting/cogstone` (Act 0 into Act 1) |
| OK | `goety:altar` | `goetydelight:kitchen` | an ectoplasmic melon cuts into ectoplasm and ice; a dish is the offering in the Vizier's ritual | 3 recipes, e.g. `goetydelight:creamy_berry_fish_paste_dumpling_with_chocolate_sauce`, `goetydelight:ectoplasmic_melon` |
| OK | `goety:spells` | `create:kinetics` | a deployer or a mechanical piston in the bombardment, earth punch and magma bomb foci | 7 recipes, e.g. `create:deployer`, `create:mechanical_piston`, `create:stockpile_switch` |
| OK | `goetydelight:kitchen` | `goety:necromancy` | ectoplasm, mystic cores, cursed metal, ice cubes, snap warts and quick-growing seeds | 55 recipes, e.g. `#c:ice_cube`, `goety:animation_core`, `goety:berserk_fungus` |
| OK | `hearth_and_timber:timber` | `alpinewhispers:biomes` | arolla pine planks, slabs and stripped logs | 7 recipes, e.g. `alpinewhispers:arolla_pine_planks`, `alpinewhispers:arolla_pine_slab`, `alpinewhispers:stripped_arolla_pine_log` |
| OK | `hearth_and_timber:timber` | `beachparty:beach` | palm planks, slabs and stripped logs | 7 recipes, e.g. `beachparty:palm_planks`, `beachparty:palm_slab`, `beachparty:stripped_palm_log` |
| OK | `hearth_and_timber:timber` | `bloomingnature:biomes` | each Blooming Nature wood's planks, slabs and stripped logs make its beams, boards, pillars and railings | 76 recipes, e.g. `bloomingnature:aspen_planks`, `bloomingnature:aspen_slab`, `bloomingnature:baobab_planks` |
| OK | `hearth_and_timber:timber` | `meadow:alpine` | pine planks and slabs | 6 recipes, e.g. `meadow:pine_planks`, `meadow:pine_slab` |
| OK | `hexalia:herbcraft` | `butterflies:bugs` | silk moth silk (Hexalia's own silk merged into it) in the silk idol | 1 recipes, e.g. `butterflies:silk` |
| OK | `hexalia:herbcraft` | `chemlib:elements` | those salts are ChemLib's dusts (sulfur, calcium oxide, sodium chloride), and Hexalia's own salt is ChemLib's | `hexalia:fire_node_from_ritual_table` (Act 0 into Act 1) |
| OK | `interiors:seats` | `create:kinetics` | a Create seat in each colour | 32 recipes, e.g. `create:black_seat`, `create:blue_seat`, `create:brown_seat` |
| OK | `irons_spellbooks:elixirs` | `farmers_spell:gluttony` | the alchemist's pot cooks an oakskin elixir with foodgeist seasoning; a wheat book cuts back to dough and arcane essence | 1 recipes, e.g. `farmers_spell:wheat_book` |
| OK | `irons_spellbooks:scribing` | `chemlib:elements` | silver in uncommon ink | 1 recipes, e.g. `chemlib:iron_ii_sulfate_dust` |
| OK | `irons_spellbooks:scribing` | `create:processing` | brass sheets in the inscription table and scroll forge; every ink is a Create mixing recipe (heated from uncommon, superheated from epic) | 2 recipes, e.g. `#c:ingots/brass`, `#c:plates/brass` |
| OK | `irons_spellbooks:spells` | `chemlib:elements` | silver in the Ironbound Tome (the Field tome stand-in); cobalt and platinum rebind the Grimoire and Codex | 1 recipes, e.g. `chemlib:iron_ii_sulfate_dust` |
| OK | `irons_spellbooks:wards` | `chemlib:elements` | silver in the five crafted ward rings | 1 recipes, e.g. `chemlib:iron_ii_sulfate_dust` |
| OK | `legendary_monsters:side_bosses` | `alexscaves:tech` | scarlet neodymium in the eyes of magma and moss (Act 3) | 2 recipes, e.g. `alexscaves:scarlet_neodymium_ingot` |
| OK | `light_bulb_addon_create_crafts_and__addions:fittings` | `create:processing` | electron tubes in the meters | `light_bulb_addon_create_crafts_and__addions:power_meter` (Act 2 into Act 4) |
| OK | `light_bulb_addon_create_crafts_and__addions:fittings` | `createaddition:power` | a capacitor in the fuse box | `light_bulb_addon_create_crafts_and__addions:fuse_box` (Act 3 into Act 3) |
| OK | `light_bulb_addon_create_crafts_and__addions:fittings` | `createaddition:rolling` | gold and electrum wire in fuses and breakers | 24 recipes, e.g. `#c:wires/copper`, `#c:wires/iron`, `createaddition:capacitor` |
| OK | `light_bulb_addon_create_crafts_and__addions:high_voltage` | `immersiveengineering:wires` | an IE MV connector in every pylon arm | `light_bulb_addon_create_crafts_and__addions:pylon_arm` (Act 4 into Act 4) |
| OK | `light_bulb_addon_create_crafts_and__addions:street` | `create:processing` | Create brass and sheets | 11 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/brass`, `create:andesite_casing` |
| OK | `light_bulb_addon_create_crafts_and__addions:street` | `createdieselgenerators:asphalt` | asphalt in the painted road lines (Act 7) | 2 recipes, e.g. `createdieselgenerators:asphalt_block` |
| OK | `manifold:grid_interface` | `createaddition:power` | a capacitor and copper wire | 7 recipes, e.g. `#c:rods/iron`, `#c:wires/copper`, `createaddition:capacitor` |
| OK | `mcwholidays:holidays` | `alpinewhispers:biomes` | the alpine garland strung with lights | 11 recipes, e.g. `alpinewhispers:garland` |
| OK | `mcwholidays:holidays` | `chipped:variants` | Chipped's orange and red oak leaves make the autumn leaf carpets | 2 recipes, e.g. `chipped:orange_oak_leaves`, `chipped:red_oak_leaves` |
| OK | `mcwholidays:holidays` | `supplementaries:decor` | Supplementaries presents stacked into present piles | 7 recipes, e.g. `supplementaries:present_blue`, `supplementaries:present_cyan`, `supplementaries:present_green` |
| OK | `megacells:bulk` | `ae2:certus` | charged certus in sky steel | `extendedae:assembler/sky_steel` (Act 7 into Act 8) |
| OK | `megacells:bulk` | `ae2:meteorites` | sky stone in sky steel | `extendedae:assembler/sky_steel` (Act 1 into Act 8) |
| OK | `megacells:bulk` | `ae2:network` | the Resonium 4k component in the bulk component | `megacells:crafting/bulk_cell_component` (Act 7 into Act 9) |
| OK | `merequester:requester` | `ae2:network` | an ME interface, a crafting accelerator and an engineering processor; a logic processor and an illuminated panel in the terminal | 3 recipes, e.g. `#ae2:illuminated_panel`, `#ae2:interface`, `ae2:crafting_accelerator` |
| OK | `merequester:requester` | `ae2:spatial` | the wireless receiver in the wireless terminal (Act 9) | 3 recipes, e.g. `#ae2:illuminated_panel`, `#ae2:interface`, `ae2:crafting_accelerator` |
| OK | `minetorio:turrets` | `create:processing` | a precision mechanism and cogwheels; a fluid tank and pipe in the flamethrower | 25 recipes, e.g. `#c:ingots/brass`, `#c:plates/obsidian`, `create:brass_hand` |
| OK | `minetorio:turrets` | `createaddition:power` | capacitors in the laser turret (Act 6) | 10 recipes, e.g. `#c:wires/copper`, `createaddition:capacitor` |
| OK | `modulargolems:golems` | `create:processing` | parts assembled on a Create line with cogwheels, a wrench and precision mechanisms; andesite alloy, brass and zinc as golem metals | 275 recipes, e.g. `#c:ingots/brass`, `#c:ingots/zinc`, `#c:plates/brass` |
| OK | `naturalist:animals` | `accdelight:dishes` | gloom cut and vesper strips render to fat | 2 recipes, e.g. `accdelight:gloom_cut`, `accdelight:vesper_strips` |
| OK | `naturalist:animals` | `amcdelight:dishes` | blubber and game cuts render to fat on the cutting board | 3 recipes, e.g. `amcdelight:blubber`, `amcdelight:game_cut`, `amcdelight:predator_cut` |
| OK | `not_enough_glyphs:glyphs` | `ars_nouveau:source` | essences in every glyph recipe | 11 recipes, e.g. `ars_nouveau:abjuration_essence`, `ars_nouveau:air_essence`, `ars_nouveau:conjuration_essence` |
| OK | `numismatics:banking` | `create:processing` | a precision mechanism in the terminal and each card | `numismatics:crafting/bank_terminal` (Act 2 into Act 2) |
| OK | `numismatics:depositors` | `create:processing` | a sturdy sheet in the brass one | `numismatics:crafting/brass_depositor` (Act 4 into Act 4) |
| OK | `numismatics:shops` | `create:processing` | brass casing and an electron tube | `numismatics:crafting/vendor` (Act 2 into Act 2) |
| OK | `offroad:wheels` | `create:processing` | casing, gearbox and belts | 7 recipes, e.g. `create:andesite_casing`, `create:belt_connector`, `create:crushing_wheel` |
| OK | `offroad:wheels` | `simulated:vehicles` | springs in the wheel mount | `offroad:wheel_mount` (Act 3 into Act 3) |
| OK | `oritech:atomic` | `ae2:network` | the advanced computing engine thinks with an AE2 calculation processor (weave, #759) | `oritech:atomicforge/advcomputer` (Act 7 into Act 8) |
| OK | `oritech:atomic` | `celestech:space` | the dubious container holds a CelesTech containment crystal (weave, #759) | `oritech:motor/dubios` (Act 8 into Act 8) |
| OK | `oritech:machines` | `create:kinetics` | machine core 1 is a ring of Create andesite casing (weave) | `oritech:crafting/core1` (Act 0 into Act 7) |
| OK | `oritech:machines` | `create:processing` | Create's crushed ore enters the fragment forge and pulverizer mid-chain, worth the raw ore (weave, #759) | `oritech:grinder/crushed/iron` (Act 1 into Act 7) |
| OK | `oritech:machines` | `create:processing` | Create's precision mechanism is the motor's gearing (weave) | `oritech:assembler/motor` (Act 2 into Act 7) |
| OK | `oritech:machines` | `createaddition:power` | every coil is wound from a Crafts & Additions copper spool (weave) | `oritech:assembler/magnet` (Act 3 into Act 7) |
| OK | `oritech:machines` | `createbiomass:biofuel` | bio-pellets for biopolymer (one biomass line) | 1 recipes, e.g. `createbiomass:bio_pellet` |
| OK | `oritech:machines` | `tfmg:industry` | fireproof bricks line the powered furnace and the foundry (weave) | `exile_core:mechanical/oritech/crafting/foundry` (Act 1 into Act 7) |
| OK | `oritech:oil` | `create:fluids` | the refinery module takes a Create fluid tank | 39 recipes, e.g. `create:andesite_casing`, `create:andesite_funnel`, `create:brass_casing` |
| OK | `pamhc2foodextended:dishes` | `pamhc2foodcore:dishes` | its staples and utensils | 828 recipes, e.g. `#c:boiledegg`, `#c:condiments/mayonaise`, `#c:groundmeats/groundfish` |
| OK | `pantographsandwires:catenary` | `create:processing` | andesite alloy and cogwheels | 17 recipes, e.g. `#c:nuggets/zinc`, `create:andesite_alloy`, `create:cogwheel` |
| OK | `petrolsparts:gearing` | `create:kinetics` | Create shafts | `petrolsparts:cutting/shaft_half_from_shaft` (Act 0 into Act 1) |
| OK | `petrolsparts:gearing` | `gnkinetics:gears` | shaftless cogwheels cut into coaxial gears and the differential | 3 recipes, e.g. `gnkinetics:shaftless_cogwheel`, `gnkinetics:shaftless_large_cogwheel` |
| OK | `quark:building_blocks` | `supplementaries:soap` | soap washes a dirty shard clear; a feather block makes a stool | 2 recipes, e.g. `supplementaries:feather_block`, `supplementaries:soap` |
| OK | `railways:trains` | `create:trains` | railway casing, track and Create train parts | 293 recipes, e.g. `#c:ingots/brass`, `#c:nuggets/brass`, `#c:nuggets/zinc` |
| OK | `railways:trains` | `framedblocks:shapes` | a framed panel | 1 recipes, e.g. `framedblocks:framed_panel` |
| OK | `railways:trains` | `quark:woods` | Quark wood slabs for azalea, blossom and ancient tracks | 36 recipes, e.g. `#railways:compat_slabs/quark/ancient`, `#railways:compat_slabs/quark/azalea`, `#railways:compat_slabs/quark/blossom` |
| OK | `railways:trains` | `twilightforest:woods` | Twilight wood slabs for its tracks | 84 recipes, e.g. `#railways:compat_slabs/twilightforest/canopy`, `#railways:compat_slabs/twilightforest/darkwood`, `#railways:compat_slabs/twilightforest/minewood` |
| OK | `rocketnautics:alloy` | `celestech:refining` | CelesTech's arc-furnace titanium ingots (#c:ingots/titanium) (weave) | `rocketnautics:mixing/titanium_alloy` (Act 8 into Act 9) |
| OK | `rocketnautics:alloy` | `create:processing` | heated mixing, pressing and copper casing | `rocketnautics:item_application/titanium_casing` (Act 0 into Act 9) |
| OK | `rocketnautics:rockets` | `create:processing` | electron tubes in the magnetic stabilizer | `exile_core:mechanical/rocketnautics/magnetic_stabilizer` (Act 2 into Act 9) |
| OK | `schematicenergistics:cannon_interface` | `ae2:network` | an ME interface and an engineering processor in its recipes | 2 recipes, e.g. `#ae2:illuminated_panel`, `ae2:engineering_processor`, `ae2:interface` |
| OK | `schematicenergistics:cannon_interface` | `create:kinetics` | brass casing, cogwheels and andesite alloy | 1 recipes, e.g. `create:andesite_alloy`, `create:brass_casing`, `create:cogwheel` |
| OK | `seeddelight:forage` | `farmersdelight:kitchen` | the cutting board and cooking pot | 6 recipes, e.g. `#c:foods/onion`, `farmersdelight:cabbage`, `farmersdelight:cabbage_leaf` |
| OK | `simulated:autopilot` | `create:processing` | brass in sequenced assembly | 32 recipes, e.g. `#c:nuggets/brass`, `#c:plates/brass`, `#c:plates/gold` |
| OK | `simulated:vehicles` | `create:processing` | brass and andesite casing, iron sheet and the engine's sequenced assembly | `simulated:analog_transmission` (Act 1 into Act 3) |
| OK | `storagedrawers:drawers` | `create:processing` | brass in the controller and controller IO | `exile_core:mechanical/storagedrawers/controller` (Act 1 into Act 3) |
| OK | `superbwarfare:emplacements` | `create:processing` | precision mechanisms | 11 recipes, e.g. `#c:plates/brass`, `create:andesite_funnel`, `create:content_observer` |
| OK | `superbwarfare:vehicles` | `createaddition:power` | electric motors | 4 recipes, e.g. `createaddition:electric_motor` |
| OK | `superbwarfare:vehicles` | `createbigcannons:munitions` | Big Cannons' shot, shells, powder charges and impact fuzes make its large shells; an autocannon cartridge makes a small shell | 3 recipes, e.g. `#createbigcannons:big_cannon_propellant_bags`, `createbigcannons:ap_shot`, `createbigcannons:autocannon_cartridge` |
| OK | `superbwarfare:vehicles` | `oritech:machines` | Oritech's motor in 27 of the vehicles (tanks, helicopters, trucks, the towers) | 28 recipes, e.g. `#c:dusts/coal`, `oritech:motor` |
| OK | `tconstruct:modifiers` | `create:kinetics` | a mechanical piston in the spring modifiers (double jump, knockback, punch, reach, multishot, bounce) | 18 recipes, e.g. `#c:ingots/brass`, `#c:ingots/zinc`, `#c:nuggets/brass` |
| OK | `tconstruct:smeltery` | `mysticalagriculture:resource_crops` | cobalt, rose gold, amethyst bronze and the Nether alloys grow as resource crops (Acts 7-8) | 7 recipes, e.g. `mysticalagriculture:amethyst_bronze_essence`, `mysticalagriculture:cobalt_essence`, `mysticalagriculture:hepatizon_essence` |
| OK | `tfmg:concrete` | `create:processing` | Create limestone crushed to limesand, cinder flour | `tfmg:crushing/limestone` (Act 1 into Act 1) |
| OK | `tfmg:industry` | `create:processing` | the coke oven is Create industrial iron (weave) | `tfmg:crafting/materials/coke_oven` (Act 1 into Act 1) |
| OK | `tfmg:industry` | `tconstruct:smeltery` | cast iron is poured into Tinkers casts (the Act 1 sand cast) | `tconstruct:smeltery/casting/metal/pig_iron/ingot_sand_cast` (Act 1 into Act 1) |
| OK | `twilightforest:dimension` | `twilightdelight:dishes` | its fiddlehead clumps, mushgloom colonies and torchberry crates cut back to Twilight's own; raw cuts cook into meef stroganoff | 5 recipes, e.g. `twilightdelight:fiddlehead_clump`, `twilightdelight:mushgloom_colony`, `twilightdelight:raw_naga_meat` |
| OK | `twilightforest:materials` | `create:contraptions` | the carminite builder is a deployer | `twilightforest:carminite_builder` (Act 1 into Act 6) |
| OK | `twilightforest:materials` | `mysticalagriculture:resource_crops` | ironwood, steeleaf, knightmetal and fiery grow as resource crops (Acts 7-8) | 4 recipes, e.g. `mysticalagriculture:fiery_ingot_essence`, `mysticalagriculture:ironwood_essence`, `mysticalagriculture:knightmetal_essence` |
| OK | `undergarden:metals` | `mysticalagriculture:resource_crops` | cloggrum, froststeel, utherium, regalium, rogdorium and forgotten metal grow as resource crops (Acts 7-8) | 6 recipes, e.g. `mysticalagriculture:cloggrum_essence`, `mysticalagriculture:forgotten_metal_essence`, `mysticalagriculture:froststeel_essence` |
| OK | `weather2:storms` | `create:processing` | electron tubes, a precision mechanism and pressed sheets in the tornado sensor, siren and deflector (Acts 3-4) | 3 recipes, e.g. `#c:ingots/brass`, `create:electron_tube`, `create:precision_mechanism` |
| UNCHECKED | `exile_core:food` | `brewery:pub` | hops and kiln-dried grains ferment into the pack's beers; its bottled beers and whiskeys empty into the same fluids | our mods' recipes are not indexed |
| UNCHECKED | `exile_core:food` | `culturaldelights:drinks` | agave and mint in tequila and the mojito; its bottled drinks empty into the pack's drink fluids | our mods' recipes are not indexed |
| UNCHECKED | `exile_core:food` | `farm_and_charm:kitchen` | yeast in every keg ferment; wild nettle in nettle beer | our mods' recipes are not indexed |
| UNCHECKED | `exile_core:heater` | `createaddition:rolling` | two copper spools, the coil | our mods' recipes are not indexed |
| UNCHECKED | `exile_core:heater` | `tfmg:industry` | fireproof bricks, the lining | our mods' recipes are not indexed |
| UNCHECKED | `exile_core:stations` | `exile_tinkers:act0_tools` | a knapped knife cuts the top of a log into its crafting stump; two bark strips tan a barked hide | our mods' recipes are not indexed |
| UNCHECKED | `exile_tinkers:act0_tools` | `exile_core:pottery` | copper cast in moulds | our mods' recipes are not indexed |
| UNCHECKED | `exile_tinkers:assembly` | `butterflies:bugs` | silk moth silk in the Hexalia prefabs | our mods' recipes are not indexed |
| UNCHECKED | `exile_tinkers:assembly` | `hexalia:herbcraft` | Hexalia's herbs, resin, element nodes and celestial crystal are the fittings of its twenty prefabs (the athame first, #1497) | our mods' recipes are not indexed |
| UNCHECKED | `exile_tinkers:assembly` | `tconstruct:tools` | Tinkers parts: blades, handles, plating and maille | our mods' recipes are not indexed |
| UNCHECKED | `exile_tinkers:modifiers` | `alexscaves:creatures` | corrodent teeth (Burrowing), shadow silk (Shrouded) and heavyweight (Wrecking), #347 | our mods' recipes are not indexed |
| UNCHECKED | `exile_tinkers:modifiers` | `deeperdarker:otherside` | sculk bone (Echolocation) and resonarium (Sonic Ward), #347; echo wood strips to bark like any log | our mods' recipes are not indexed |
| UNCHECKED | `exile_tinkers:molten` | `molten_metals:pour` | the iron ingot mold: filled by a spout it becomes the filled mold | our mods' recipes are not indexed |
| UNCHECKED | `hexalia:herbcraft` | `exile_core:chemistry` | each element node takes the lab's salt of its element: sulfur, quicklime, saltpeter and salt | our mods' recipes are not indexed |
| UNCHECKED | `tconstruct:tools` | `exile_tinkers:act0_tools` | cordage, bark and rawhide bindings as Act 0 materials | our mods' recipes are not indexed |
