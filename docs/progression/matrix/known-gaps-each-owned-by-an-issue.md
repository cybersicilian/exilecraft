# The compatibility matrix: Known gaps (each owned by an issue)

_A part of [matrix.md](../matrix.md), split there to stay under the size limit._

## Known gaps (each owned by an issue)

- `exile_core:belt_pulleys`: dead end: nothing takes from it and it is no leaf (#2383)
- `manifold:research`: dead end: nothing takes from it and it is no leaf (#1145)
- `monsterexpansion:hunts`: dead end: nothing takes from it and it is no leaf (#1470)
- `offroad:earthworks`: dead end: nothing takes from it and it is no leaf (#381)

## Seams in the recipes that no link declares

Recipe links (3 or more recipes) between two placed mods that the matrix doesn't name, leaving out vanilla on either side (the index holds Minecraft's and NeoForge's jars, `index_jars.py --vanilla`, so a vanilla or `#c:` tag is no one mod's part). Not an error: either declare the link (it is part of the weave) or leave it (incidental, such as a shared decorative block).

| Consumer | Supplier | Recipes | Example parts |
| --- | --- | --- | --- |
| farmersdelight | kaleidoscope_cookery | 9 | `kaleidoscope_cookery:stuffed_dough_food` |
| exile_core | ae2 | 4 | `#c:gems/certus_quartz`, `ae2:charged_certus_quartz_crystal` |
| exile_core | ars_nouveau | 4 | `ars_nouveau:air_essence`, `ars_nouveau:glyph_dispel`, `ars_nouveau:green_archwood_log`, `ars_nouveau:purple_archwood_log` |
| exile_core | neovitae | 4 | `neovitae:blood_stained_glass`, `neovitae:bloodstone_brick`, `neovitae:tabula_animata` |
| exile_core | irons_spellbooks | 3 | `#irons_spellbooks:blood_focus`, `irons_spellbooks:legendary_ink` |
| chemlib | oritech | 3 | `oritech:copper_gem`, `oritech:iron_gem`, `oritech:nickel_gem` |
| createcafe | farm_and_charm | 3 | `#c:foods/strawberry`, `#c:fruits/strawberries`, `#neoforge:fruits/strawberry` |
| goety | tconstruct | 3 | `tconstruct:tinkers_anvil` |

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
| `immersive_armors` | gear | Its ten sets come in as Exile Tinkers prefabs and look templates (rule 6, #1007): its own pieces are hidden and their recipes removed, and the jar stays for the models. Counted under exile_tinkers:assembly. |
| `immersive_portals_core` | bosses | Left the pack (Ian, 2026-11-30, #1228; ROSTER, Not added on purpose): its see-through doorways cost every player all the time. Exile Core's SeeThroughPortals stays as the extension point and returns empty, so the Descent takes its plain-teleport fallback. |
| `infiniverse` | ars | Dimension library bundled in the Ars jar; registers no content (the planarium that used it is cut). |
| `integrated_api` | aether | Library for Integrated Aether's structures; no content of its own. |
| `irons_lib` | magic | Library for Iron's Spells; its two blocks are Patreon cosmetics and cut. |
| `irons_patreon_lib` | magic | Iron's Patreon cosmetics inside Iron's Lib; both blocks cut. |
| `jd_resource_nodes` | factory-sim | Cut with its mod (Ian, 2026-11-30: "Universally, I don't like the ore system in the vision of the mod I have"); its ledger rows stay as cuts. Satiscraftory's miners read real ore instead (#1271). |
| `lithostitched` | bosses | World generation library; no content. |
| `mantle` | gear | Neo Mantle: library for Neo Tinkers'; no content. |
| `manure` | nature | Not in the pack: Serilum's Manure is not installed (only its library, Collective, names the item in its bundled lang). Livestock manure is Exile Core's night soil (exile_core:body). |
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
| `smart_bounds` | create-core | QoL: easier schematic bounds selection; no content of its own. |
| `sophisticatedcore` | storage | Library for Sophisticated Backpacks; its two items are cut. |
| `starbunclemania` | ars | Not in the pack: only ids named by Create Ars Compat's optional data; all hidden. |
| `streamsreflowing` | bosses | Left the pack (Ian, 2026-12-01): every body of water joins Exile Wilderness's drainage plan to the Boundary Seas (#1578). |
| `struts` | create-core | Library (Strut Your Stuff) for Create: Bits 'n' Bobs; no content of its own. |
| `teallib` | fauna | Library for Spawn (Teal Lib); its one item, a test mannequin, is hidden. |
| `trashslot` | storage | An inventory-screen slot that deletes items; no items or blocks (the job of the cut Trash Cans). |
| `yet_another_config_lib_v3` | fauna | Config library. |
| `yungsbridges` | bosses | No longer in the pack: replaced by Abridged (Ian, 2026-11-29). |
| `zeta` | quark | Library for Quark; no content of its own. |
