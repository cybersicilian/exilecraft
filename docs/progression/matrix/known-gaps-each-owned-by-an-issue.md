# The compatibility matrix: Known gaps (each owned by an issue)

_A part of [matrix.md](../matrix.md), split there to stay under the size limit._

## Known gaps (each owned by an issue)

- `exile_core:belt_pulleys`: dead end: nothing takes from it and it is no leaf (#2383)
- `manifold:research`: dead end: nothing takes from it and it is no leaf (#1145)
- `monsterexpansion:hunts`: dead end: nothing takes from it and it is no leaf (#1470)

## Seams in the recipes that no link declares

Recipe links (3 or more recipes) between two placed mods that the matrix doesn't name, leaving out vanilla on either side (the index holds Minecraft's and NeoForge's jars, `index_jars.py --vanilla`, so a vanilla or `#c:` tag is no one mod's part). Not an error: either declare the link (it is part of the weave) or leave it (incidental, such as a shared decorative block).

| Consumer | Supplier | Recipes | Example parts |
| --- | --- | --- | --- |
| pamhc2foodextended | pamhc2crops | 179 | `#c:crops/blackberry`, `#c:crops/broccoli`, `#c:crops/cauliflower`, `#c:crops/celery` |
| pamhc2foodextended | farmersdelight | 123 | `#c:crops/onion`, `#c:crops/tomato`, `#c:pasta`, `farmersdelight:chicken_sandwich` |
| pamhc2foodextended | fruitsdelight | 115 | `#c:crops/lemon`, `#c:crops/mango`, `#c:crops/orange`, `#c:crops/peach` |
| pamhc2foodextended | pamhc2trees | 95 | `#c:citrusfruits`, `#c:crops/apricot`, `#c:crops/grapefruit`, `#c:crops/jackfruit` |
| pamhc2foodextended | bakery | 63 | `bakery:toast` |
| pamhc2foodextended | culturaldelights | 57 | `#c:crops/avocado`, `#c:crops/bean`, `#c:crops/cucumber`, `#c:crops/eggplant` |
| pamhc2foodextended | rusticdelight | 54 | `#c:crops/bellpepper`, `rusticdelight:batter`, `rusticdelight:fried_chicken` |
| pamhc2foodextended | ubesdelight | 52 | `#c:crops/garlic`, `#c:crops/ginger` |
| pamhc2foodextended | farm_and_charm | 44 | `#c:crops/barley`, `#c:crops/corn`, `#c:crops/lettuce`, `#c:crops/oats` |
| pamhc2foodextended | expandeddelight | 36 | `#c:crops/asparagus`, `#c:crops/chilipepper`, `#c:crops/cinnamon`, `#c:crops/cranberry` |
| create | bloomingnature | 33 | `bloomingnature:aspen_slab`, `bloomingnature:baobab_slab`, `bloomingnature:cactus_slab`, `bloomingnature:chestnut_slab` |
| exile_core | ae2 | 28 | `#c:gems/certus_quartz`, `#c:silicon`, `ae2:annihilation_core`, `ae2:cell_component_4k` |
| pamhc2foodextended | chemlib | 28 | `#c:salt` |
| pamhc2foodextended | vinery | 26 | `#c:crops/cherry`, `#c:crops/grape`, `#c:fruits/cherry`, `#c:fruits/grapes` |
| create_submarine | create | 25 | `create:andesite_alloy`, `create:andesite_casing`, `create:brass_sheet`, `create:copper_nugget` |
| pamhc2foodcore | rusticdelight | 25 | `rusticdelight:batter`, `rusticdelight:fried_chicken` |
| pamhc2foodextended | garnished | 24 | `#c:crops/almond`, `#c:crops/cashew`, `#c:crops/chestnut`, `#c:crops/pecan` |
| pamhc2foodextended | create | 22 | `create:bar_of_chocolate` |
| exile_core | exile_frontier | 21 | `#c:ingots/fulgurium`, `#c:ores/prismium`, `#c:ores/pyrrhium`, `#c:ores/tensium` |
| draconicevolution | createaddition | 20 | `#c:wires/copper` |
| hbm | chemlib | 20 | `#c:dusts/boron`, `#c:dusts/graphite`, `#c:ingots/beryllium`, `#c:ingots/platinum` |
| exile_core | ars_nouveau | 19 | `#c:gems/source`, `ars_nouveau:air_essence`, `ars_nouveau:arcane_core`, `ars_nouveau:archwood_planks` |
| create | goety | 18 | `goety:chorus_slab`, `goety:corrupt_chorus_slab`, `goety:haunted_slab`, `goety:marsh_slab` |
| exile_wilderness | create | 18 | `#c:ingots/brass`, `create:cut_asurine_bricks`, `create:cut_crimsite_bricks`, `create:cut_ochrum_bricks` |
| pamhc2foodcore | farmersdelight | 15 | `#c:pasta`, `farmersdelight:melon_juice`, `farmersdelight:minced_beef` |
| pamhc2foodcore | pamhc2foodextended | 15 | `#c:cookingoil` |
| draconicevolution | exile_wilderness | 14 | `#c:glass_blocks/crystal` |
| chemlib | tconstruct | 13 | `#c:ingots/cobalt`, `#tconstruct:casts/multi_use/plate`, `#tconstruct:casts/single_use/plate` |
| exile_core | satiscraftory | 13 | `#c:screws` |
| exile_core | undergarden | 13 | `undergarden:grongle_planks`, `undergarden:rogdorium`, `undergarden:smogstem_planks`, `undergarden:wigglewood_planks` |
| pamhc2foodcore | create_confectionery | 13 | `create_confectionery:caramel`, `create_confectionery:cocoa_powder`, `create_confectionery:marshmallow` |
| exile_tinkers | createaddition | 12 | `#c:rods/iron`, `#c:wires/copper`, `#c:wires/electrum`, `#c:wires/gold` |
| hbm | create | 12 | `create:deployer`, `create:fluid_pipe`, `create:mechanical_piston`, `create:rope_pulley` |
| pamhc2foodextended | brewery | 12 | `brewery:mashed_potatoes`, `brewery:sausage` |
| exile_core | astikorcartsredux | 11 | `astikorcartsredux:wheel` |
| exile_core | immersiveengineering | 11 | `#c:storage_blocks/raw_silver`, `#c:wires/steel`, `immersiveengineering:coil_lv`, `immersiveengineering:component_steel` |
| create | createaddition | 10 | `#c:rods/iron`, `#c:wires/copper`, `#c:wires/electrum` |
| create | tconstruct | 10 | `#tconstruct:casts/multi_use/nugget`, `#tconstruct:casts/multi_use/plate`, `#tconstruct:casts/single_use/nugget`, `#tconstruct:casts/single_use/plate` |
| createcafe | pamhc2trees | 10 | `#c:fruits/apricot`, `#c:fruits/dragonfruit`, `#c:fruits/gooseberry`, `#c:fruits/grapefruit` |
| pamhc2foodextended | create_confectionery | 10 | `create_confectionery:caramel`, `create_confectionery:cocoa_powder`, `create_confectionery:marshmallow` |
| create | undergarden | 9 | `undergarden:grongle_slab`, `undergarden:smogstem_slab`, `undergarden:wigglewood_slab` |
| exile_tinkers | draconicevolution | 9 | `#c:ingots/draconium`, `draconicevolution:awakened_core`, `draconicevolution:awakened_draconium_ingot`, `draconicevolution:chaos_shard` |
| farmersdelight | kaleidoscope_cookery | 9 | `kaleidoscope_cookery:stuffed_dough_food` |
| not_enough_glyphs | exile_core | 9 | `exile_core:congealed_blood`, `exile_core:nightlace_bloom`, `exile_core:sunwort_bloom`, `exile_core:timer_1s` |
| pamhc2foodextended | alexsmobs | 9 | `#c:crops/banana`, `#c:fruits/banana` |
| aeroworks | createaddition | 8 | `#c:rods/iron`, `#c:wires/copper` |
| create | botania | 8 | `#botania:petals`, `botania:dreamwood_slab`, `botania:livingwood_slab`, `botania:mana_powder` |
| create | satiscraftory | 8 | `#c:screws` |
| createaddition | tconstruct | 8 | `#tconstruct:casts/multi_use/plate`, `#tconstruct:casts/multi_use/rod`, `#tconstruct:casts/multi_use/wire`, `#tconstruct:casts/single_use/plate` |
| createpropulsion | createaddition | 8 | `#c:wires/copper` |
| draconicevolution | create | 8 | `create:analog_lever`, `create:fluid_pipe`, `create:mechanical_bearing`, `create:mechanical_saw` |
| exile_tinkers | quark | 8 | `quark:black_corundum_cluster`, `quark:blue_corundum_cluster`, `quark:green_corundum_cluster`, `quark:indigo_corundum_cluster` |
| satiscraftory | immersiveengineering | 8 | `immersiveengineering:blastbrick`, `immersiveengineering:coil_lv`, `immersiveengineering:component_steel`, `immersiveengineering:connector_lv_relay` |
| create | garnished | 7 | `garnished:nut_slab`, `garnished:sepia_slab`, `garnished:torrid_blend` |
| pamhc2foodextended | spawn | 7 | `#c:crops/date`, `#c:fruits/date` |
| brewinandchewin | brewery | 6 | `brewery:beer_barley`, `brewery:beer_haley`, `brewery:beer_hops`, `brewery:beer_nettle` |
| create | alexscaves | 6 | `alexscaves:pewen_slab`, `alexscaves:thornwood_slab` |
| create | hexalia | 6 | `hexalia:cottonwood_slab`, `hexalia:willow_slab` |
| create | spawn | 6 | `spawn:date_slab`, `spawn:rotten_slab` |
| cyberspace | createaddition | 6 | `#c:wires/copper` |
| exile_core | celestech | 6 | `celestech:containment_crystal`, `celestech:quantum_circuit`, `celestech:stardust` |
| exile_core | deeperdarker | 6 | `deeperdarker:echo_planks`, `deeperdarker:soul_dust` |
| exile_core | neovitae | 6 | `neovitae:blood_stained_glass`, `neovitae:bloodstone_brick`, `neovitae:rune_blank`, `neovitae:sands_of_vitae` |
| hbm | createaddition | 6 | `#c:wires/copper` |
| merequester | createaddition | 6 | `#c:wires/copper` |
| pamhc2foodcore | chemlib | 6 | `#c:salt` |
| pamhc2foodextended | autumnity | 6 | `#c:crops/maple` |
| create_high_seas | create | 5 | `create:copycat_panel`, `create:iron_sheet`, `create:propeller`, `create:shaft` |
| createaddition | exile_tinkers | 5 | `#exile_core:tools/files` |
| exile_core | aether | 5 | `aether:ambrosium_shard`, `aether:skyroot_planks` |
| exile_core | cyberspace | 5 | `cyberspace:graphene_mesh`, `cyberspace:quantum_core` |
| exile_core | immersive_weathering | 5 | `immersive_weathering:charred_planks`, `immersive_weathering:sandy_dirt` |
| exile_core | rocketnautics | 5 | `rocketnautics:lunar_regolith`, `rocketnautics:titanium_alloy`, `rocketnautics:titanium_alloy_sheet` |
| exile_frontier | create | 5 | `#c:ingots/brass`, `#c:plates/brass`, `create:nozzle`, `create:precision_mechanism` |
| exile_frontier | tconstruct | 5 | `#c:ingots/cobalt`, `tconstruct:ender_slime_crystal`, `tconstruct:seared_brick`, `tconstruct:sky_congealed_slime` |
| exile_tinkers | exile_wilderness | 5 | `#c:ingots/enderite`, `exile_wilderness:gorgon_eye`, `exile_wilderness:hoplite_spearhead`, `exile_wilderness:larvikite_core` |
| exile_tinkers | irons_spellbooks | 5 | `#c:ingots/pyrium`, `irons_spellbooks:divine_pearl`, `irons_spellbooks:lightning_bottle` |
| pamhc2foodcore | bakery | 5 | `bakery:toast` |
| pamhc2foodcore | expandeddelight | 5 | `expandeddelight:apple_juice`, `expandeddelight:sweet_berry_jelly`, `expandeddelight:sweet_berry_juice` |
| pamhc2foodextended | fishofthieves | 5 | `#c:fruits/pomegranate` |
| pamhc2foodextended | herbalbrews | 5 | `#c:crops/tealeaf` |
| pamhc2foodextended | twilightdelight | 5 | `twilightdelight:blackberry_jelly`, `twilightdelight:raspberry_jelly` |
| ae2wtlib | createaddition | 4 | `#c:wires/copper` |
| chemlib | culturaldelights | 4 | `culturaldelights:salt_block`, `culturaldelights:salt_spike` |
| chemlib | oritech | 4 | `oritech:coal_dust`, `oritech:copper_gem`, `oritech:iron_gem`, `oritech:nickel_gem` |
| create_submarine | createaddition | 4 | `#c:wires/copper` |
| create_submarine | simulated | 4 | `simulated:gyroscopic_mechanism`, `simulated:rope_coupling`, `simulated:spring` |
| createdieselgenerators | farmersdelight | 4 | `#farmersdelight:hanging_canvas_signs` |
| cyberspace | ae2 | 4 | `ae2:calculation_processor`, `ae2:engineering_processor`, `ae2:fluix_crystal`, `ae2:logic_processor` |
| draconicevolution | exile_core | 4 | `exile_core:arcana_bench`, `exile_core:steel_gear` |
| exile_core | alpinewhispers | 4 | `alpinewhispers:arolla_pine_planks` |
| exile_core | autumnity | 4 | `autumnity:maple_planks` |
| exile_core | beachparty | 4 | `beachparty:palm_planks` |
| exile_core | draconicevolution | 4 | `draconicevolution:chaos_shard`, `draconicevolution:draconium_core`, `draconicevolution:draconium_ingot`, `draconicevolution:particle_generator` |
| exile_core | meadow | 4 | `meadow:pine_planks` |
| exile_core | pantographsandwires | 4 | `#c:ingots/graphite`, `pantographsandwires:graphite_ingot` |
| exile_core | superbwarfare | 4 | `superbwarfare:barbed_wire`, `superbwarfare:cemented_carbide_ingot` |
| exile_core | trailandtales_delight | 4 | `trailandtales_delight:crystal_wood_planks` |
| light_bulb_addon_create_crafts_and__addions | satiscraftory | 4 | `#c:screws` |
| not_enough_glyphs | create | 4 | `create:clockwork_bearing`, `create:filter`, `create:sweet_roll` |
| numismatics | createaddition | 4 | `#c:wires/copper` |
| oritech | exile_wilderness | 4 | `#c:glass_blocks/crystal` |
| oritech | satiscraftory | 4 | `#c:screws` |
| pamhc2foodcore | create | 4 | `create:bar_of_chocolate` |
| rocketnautics | createaddition | 4 | `#c:wires/copper` |
| chemlib | celestech | 3 | `#c:dusts/ilmenite`, `celestech:spodumene` |
| chemlib | exile_core | 3 | `exile_core:alum`, `exile_core:beryl_crystal`, `exile_core:raw_tin_block` |
| create | aether | 3 | `aether:skyroot_slab` |
| create | alpinewhispers | 3 | `alpinewhispers:arolla_pine_slab` |
| create | autumnity | 3 | `autumnity:maple_slab` |
| create | beachparty | 3 | `beachparty:palm_slab` |
| create | expandeddelight | 3 | `expandeddelight:cinnamon_slab` |
| create | farmersdelight | 3 | `farmersdelight:canvas`, `farmersdelight:organic_compost` |
| create | fishofthieves | 3 | `fishofthieves:coconut_slab` |
| create | immersive_weathering | 3 | `immersive_weathering:charred_slab` |
| create | meadow | 3 | `meadow:pine_slab` |
| create | trailandtales_delight | 3 | `trailandtales_delight:crystal_wood_slab` |
| dustydecorations | farmersdelight | 3 | `farmersdelight:canvas` |
| exile_core | irons_spellbooks | 3 | `#irons_spellbooks:blood_focus`, `irons_spellbooks:legendary_ink` |
| exile_frontier | exile_wilderness | 3 | `#c:glass_blocks/crystal`, `#c:ingots/enderite` |
| goety | tconstruct | 3 | `tconstruct:tinkers_anvil` |
| not_enough_glyphs | botania | 3 | `#c:gems/mana_pearl`, `botania:redirective_lens`, `botania:rune_of_air` |
| pamhc2crops | createcafe | 3 | `#c:crops/cassava` |
| pamhc2crops | farmersdelight | 3 | `#c:crops/onion` |
| pamhc2crops | herbalbrews | 3 | `#c:crops/tealeaf` |
| pamhc2crops | ubesdelight | 3 | `#c:crops/garlic` |
| pamhc2foodcore | culturaldelights | 3 | `culturaldelights:ice_cream`, `culturaldelights:vinegar` |
| pamhc2foodextended | createcafe | 3 | `#c:crops/coffeebean`, `createcafe:iced_coffee` |
| pamhc2trees | alexscaves | 3 | `alexscaves:pine_nuts` |
| pamhc2trees | crittersandcompanions | 3 | `crittersandcompanions:acorn` |
| wok_and_bowl | naturalist | 3 | `naturalist:bushmeat`, `naturalist:mammoth_meat`, `naturalist:venison` |

## Excluded

| Mod | Family | Why |
| --- | --- | --- |
| `accessories` | aether | Embedded in the Aether for its accessory slots; every Aether accessory is cut and its tab hidden (accessories are Curios). |
| `aero_cam_sync` | vehicles | Aeronautics Camera Sync: the client camera turns with the deck you stand on; no content. Required by Aeronautics Player Tilt, and one job with it (riding a tilting deck). |
| `almostunified` | materials | Library and config only: it folds duplicate materials into the canonical item; no content of its own. |
| `apothic_attributes` | gear | Attribute library (crit, life steal, armour pierce) that affixes and gems roll on; its potion effects ride on Core's alchemy flasks. No items of its own. |
| `apothic_spawners` | gear | Spawner module cut by config (#49): runes and modifiers removed, spawners stay fixed. Inert; may leave the manifest. |
| `ars_elemental` | ars | Not a mod in the pack: Not Enough Glyphs registers four glyphs under this namespace (arc and homing projectile and their propagators). Counted under not_enough_glyphs:glyphs. |
| `better_material` | materials | All content cut (material scrap, auto tuff); its tuff crushing override goes back to Create's. |
| `betterdeserttemples` | bosses | All content cut: its structure set is off (frequency 0 in Exile Wilderness), replaced by the Reliquary (#157); the jar leaves the roster once the rebuild passes the tour. |
| `betterstrongholds` | bosses | Left the pack with strongholds (Ian, 2026-12-01: ditch strongholds); the Sealed Gate, built by Exile Wilderness, holds the End portal and the stronghold's chests. |
| `betterwitchhuts` | bosses | All content cut: its structure set is off (frequency 0 in Exile Wilderness), replaced by the hedge hut (#157); the jar leaves the roster once the rebuild passes the tour. |
| `blueprint` | nature | Library for Autumnity (Team Abnormals): its modded biome slices place Autumnity's biomes; its one block, the template chest, is technical and hidden. |
| `brandonscore` | endgame | Library for Draconic Evolution. |
| `codechickenlib` | endgame | Shared library for mod integrations. |
| `codxlib` | fauna | Library for Alex's Mobs. |
| `coroutil` | nature | Library for Weather, Storms & Tornadoes. |
| `cosycritters` | fauna | Client only: ambient particles (birds, moths, tiny spiders), no items, mobs or recipes. Its tells are in the ledger's mechanic rows (docs/progression/design-calls-mod-wave-1201-b.md). |
| `create_better_motors` | create-power | All content cut: stat tiers of the Crafts & Additions motor and alternator plus an off-table ore. |
| `create_mixed_casing` | create-core | All content cut: merged into Create Encased (wave 3, design call 9). |
| `create_new_age` | create-power | No longer in the pack (#1106, Ian 2026-11-30): its solar heating plate was the last kept piece; the factory engine grid (biomass burner Act 6, geothermal vents Act 7) and Oritech's big solar panel (Act 8) cover it. Every row is cut. |
| `create_power_loader` | create-core | All content cut (#72): chunk keeping is Exile Commons' towns and Outpost Deeds; Create trains run through unloaded chunks without a loader. |
| `create_stats` | create-power | All content cut: a third wire, battery and motor network with readouts in RPM and su. |
| `create_wooden_sails` | decor | All content cut: its 11 sail recipes are removed for Create: Things and Misc's wooden sails (ruling R5). |
| `createbb` | materials | No longer in the pack: Broken Bad was removed (materials design call 3); reagents are ChemLib compounds, effects Exile Core flasks. |
| `createchromaticreturn` | materials | All items merged into Create's own chromatic compound, refined radiance and shadow steel; its three rewritten mixer recipes make Create's items (create-core places them). |
| `createmadlab` | materials | No longer in the pack: Mad Lab was removed with Broken Bad (materials design call 3). |
| `createmetallurgy` | materials | All content cut or merged: the foundry and casting go to the Tinkers smeltery and Create mixer, its steel, coke, dusts and tungsten into Alloyed, TFMG and ChemLib. |
| `createoreexcavation` | materials | Cut (#1043; IE call 3): endless veins break finite early and repeat IE's excavator, the one vein system (finite veins, Act 6); zinc and lead come from exile-ores. All its recipes are removed and its items hidden. |
| `createornithopterglider` | vehicles | Cut (Ian, 2026-11-29: "Paraglider early, cut glider"): Paragliders is the one glider. |
| `createschematicchecker` | create-core | QoL: compares a placed build with its schematic; no content of its own. |
| `createtrackmap` | vehicles | A web map served outside the game, disabled by config (vehicles design call 4 recommends dropping it); no items. |
| `createtranscontinental` | vehicles | Cut 2026-12-01 (Ian: get rid of the infinite railway): roads (Via Romana) are the world's travel network; players lay railways with Create. |
| `creatingspace` | late-tech | Dropped from the pack (hook 11, #120): design call 1 gives space to Cosmonautics and CelesTech. |
| `cucumber` | nature | Library for Mystical Agriculture. |
| `cumulus_menus` | aether | Embedded in the Aether: its title-screen menus. |
| `curios` | storage | Library: the accessory and back slots (the backpack is worn there); no items of its own. |
| `deep_aether` | aether | Not in the pack: only ids named by Integrated Aether's and Ascended Quark's optional data; all hidden. |
| `enhancedcelestials` | nature | Left the pack on 2026-11-30 (ROSTER): Enhanced Celestials 6 was replaced by Enhanced Celestials 2's Core and Default Lunar Events, placed above. |
| `exile_compat` | exile | Mixin patches between other mods; no content. |
| `exile_lens` | exile | Dev-only screenshot client; not in the pack. |
| `extendedwrenches` | create-core | All content cut: a second wrench; Create's wrench is the one (wave 3). |
| `fastitemframes` | decor | Cut: Botania declares it incompatible (#881); vanilla item frames stay. |
| `fragmentum` | depths | Library for Aquamirae. |
| `frameworks` | frameworks | Not a mod: the ledger's namespace for the framework rulings (#139). Their owners are placed where they live: create:fluids (fluid transport), tconstruct:smeltery (molten metals), chemlib:elements (gases as fluids), create_dragons_plus:fan_types (the dye fluid) and supplementaries:soap (clearing colour). |
| `frogport_overhaul` | create-core | No items: it reworks how Create's frogports behave (counted under create:packages). |
| `ftblibrary` | frameworks | Library for FTB Ultimine; its two items are technical and hidden. |
| `guideme` | magic | Guide library for AE2; its item is hidden. |
| `hapi` | fauna | Library for Hybrid Birds. |
| `immersive_armors` | gear | Nine sets have Tinkers prefabs. The tenth supplies a look for the slimesuit. All ten looks use Immersive Armors models, with the original gear hidden. The emerald chestplate has no prefab. |
| `immersive_portals_core` | bosses | Left the pack (Ian, 2026-11-30, #1228; ROSTER, Not added on purpose): its see-through doorways cost every player all the time. Exile Core's SeeThroughPortals stays as the extension point and returns empty, so the Descent takes its plain-teleport fallback. |
| `infiniverse` | ars | Dimension library bundled in the Ars jar; registers no content (the planarium that used it is cut). |
| `integrated_api` | aether | Library for Integrated Aether's structures; no content of its own. |
| `irons_lib` | magic | Library for Iron's Spells; its two blocks are Patreon cosmetics and cut. |
| `irons_patreon_lib` | magic | Iron's Patreon cosmetics inside Iron's Lib; both blocks cut. |
| `jd_resource_nodes` | factory-sim | Cut with its mod (Ian, 2026-11-30: "Universally, I don't like the ore system in the vision of the mod I have"); its ledger rows stay as cuts. Satiscraftory's miners read real ore instead (#1271). |
| `lithostitched` | bosses | World generation library; no content. |
| `mantle` | gear | Neo Mantle: library for Neo Tinkers'; no content. |
| `manure` | nature | Not in the pack: Serilum's Manure is not installed (only its library, Collective, names the item in its bundled lang). Livestock manure is Exile Core's night soil (exile_core:body). |
| `mcendgame` | endgame | Fabric mod absent from the pack. Haunts supply its role. |
| `mechanicals` | create-core | Library (Mechanicals Lib) for Create Mechanical Extruder; its one item is hidden. |
| `mint_lib` | fishing | library for Better Fishtanks |
| `modonomicon` | vitae | Library for Neo Vitae's guide book (Scriptura Vitae); the book stays until the Ledger holds it. |
| `moogs_structures` | bosses | Library for Moog's Voyager Structures; no content. |
| `moonlight` | weathering | Library for Immersive Weathering (and Supplementaries): dynamic wood and leaves sets, configs; no content of its own. |
| `moremobvariants` | fauna | Set aside (#631): its common code loads a client class, so the server cannot start. Coats and small traits on vanilla mobs by biome when it returns. |
| `nitrogen_internals` | aether | Embedded in the Aether: its shared library. |
| `ntgl` | guns | Runtime library for Create: Gunsmithing; its own items and example guns are cut. |
| `nuggets` | ars | Library bundled in the Ars jar; registers no content. |
| `patchouli` | magic | Book library (Apotheosis, Botania); its books are hidden for the Ledger. |
| `petrolpark` | create-core | Library for Petrol's Parts; its shared items are hidden or internal, and its drying rack is cut for Twilight Forest's. |
| `polymorph` | storage | QoL with no content: picks between recipes that unification leaves in conflict. |
| `powergrid` | create-power | All content cut: a second electricity system; its logic parts are Exile Core wiring's job (design call 1). |
| `railwaysuntold` | vehicles | Not added on purpose (ROSTER): it froze the server 40-140 s per route and broke Dynamic Trees. |
| `resourcefulconfig` | fauna | Config library. |
| `sauce` | ars | Sauce Library, bundled in Not Enough Glyphs: test and template ids, all hidden; nothing in the pack makes or drops them. |
| `smart_bounds` | create-core | Adjusts the client render bounds of Create block entities such as arms and belts. |
| `sophisticatedcore` | storage | Library for Sophisticated Backpacks; its two items are cut. |
| `starbunclemania` | ars | Not in the pack: only ids named by Create Ars Compat's optional data; all hidden. |
| `streamsreflowing` | bosses | Left the pack (Ian, 2026-12-01): every body of water joins Exile Wilderness's drainage plan to the Boundary Seas (#1578). |
| `struts` | create-core | Library (Strut Your Stuff) for Create: Bits 'n' Bobs; no content of its own. |
| `teallib` | fauna | Library for Spawn (Teal Lib); its one item, a test mannequin, is hidden. |
| `trashslot` | storage | An inventory-screen slot that deletes items; no items or blocks (the job of the cut Trash Cans). |
| `yet_another_config_lib_v3` | fauna | Config library. |
| `yungsbridges` | bosses | No longer in the pack: replaced by Abridged (Ian, 2026-11-29). |
| `zeta` | quark | Library for Quark; no content of its own. |
