"""The Wake and Settling's eight ring biomes (#1661, docs/biome-expansion.md 3b), rows of gen_ring_biomes.py's table.

Wake: Orchard Vale, Hedgerow Country, Hay Meads, Gall-Oak Pasture. Settling: Pinewood Barrens, Wild Rice Mere, Loess
Bluffs, Gorse Common. Each is palette-only on its `like` ground (rings/overworld.json slot_sharing.like), its own
temperature and rainfall near that ground's so slot sharing deals it in (ClimateMatch). Every one reuses the pack:
Fruits Delight's and HarvestCraft's fruit trees and Quark's hedges as Dynamic Trees species and blocks, Farmer's
Delight's wild rice, Immersive Weathering's silt as the loess. Trees are Dynamic Trees' (exile-core
trees/exile_core/world_gen/default.json). The blocks still to come (gorse, the resin tap, oak galls) are their own
issues; until they land, each biome's ground and plants stand in for them (docs/biomes.md "The Wake and Settling's
eight: as built").
"""
from biomegen import mob
from ringtable import LOCAL, TOP, VEGETAL, WATER, biome, flowers, ground, landform, layer, mix, one, patches, scatter

WAKE_TAGS = ["c:is_temperate/overworld", "minecraft:has_structure/mineshaft"]

biome("orchard_vale", "Orchard Vale", "wake", "flower_forest", "flower_forest", 0.7, 0.8,
      {"grass_color": 0x7DB255, "foliage_color": 0x6CA645},
      drop=["trees_flower_forest", "patch_sugar_cane", "patch_pumpkin"],
      # Wild apple, pear and plum gone feral in old grass (Dynamic Trees, sparse): scions before anyone plants.
      add={VEGETAL: [scatter("orchard_old_grass", "patch_tall_grass", 3), scatter("orchard_grass", "patch_grass", 5)]},
      creatures=[mob("minecraft:rabbit", 6, 2, 3), mob("minecraft:fox", 3, 1, 2), mob("minecraft:pig", 3, 2, 3)],
      mods={"naturalist": [mob("naturalist:deer", 5, 1, 3)]},
      tags=WAKE_TAGS + ["minecraft:is_forest", "c:is_forest", "c:is_floral"])

biome("hedgerow_country", "Hedgerow Country", "wake", "plains", "plains", 0.75, 0.5,
      {"grass_color": 0x86B356, "foliage_color": 0x6FA347},
      drop=["trees_plains", "patch_sugar_cane", "patch_pumpkin"],
      # Small fields walled by old hedges (Quark's oak hedge, its dark oak the blackthorn), a gateway in every side and
      # flowers along the foot. Hawthorns stand in the hedgerows (Dynamic Trees, Fruits Delight's hawberry).
      add={LOCAL: [landform("hedged_field", 2, shape="hedge", radius=(7, 12), height=(1, 2),
                            body=one("quark:oak_hedge"), inner=one("quark:dark_oak_hedge"), inner_chance=0.25,
                            dressing=mix(short_grass=6, poppy=1, oxeye_daisy=1, dandelion=1), dressing_chance=0.5)],
           VEGETAL: [scatter("hedgerow_grass", "patch_grass", 6)]},
      creatures=[mob("minecraft:sheep", 8, 2, 4), mob("minecraft:cow", 6, 2, 3), mob("minecraft:rabbit", 4, 2, 3)],
      tags=WAKE_TAGS + ["c:is_plains"])

biome("hay_meads", "Hay Meads", "wake", "plains", "plains", 0.8, 0.55,
      {"grass_color": 0x91BD59, "foliage_color": 0x77AB2F},
      drop=["trees_plains", "patch_sugar_cane", "patch_pumpkin"],
      # Meadow grass standing tall and thick, cut into straw and hay (Farmer's Delight's knife, Tinkers' scythe),
      # with the hay meadow's flowers through it. No trees.
      add={VEGETAL: [scatter("meads_tall_grass", "patch_tall_grass", 10), scatter("meads_grass", "patch_grass", 10),
                     flowers("meads_flowers", mix(oxeye_daisy=3, cornflower=2, dandelion=1, poppy=1), 32, 2)]},
      creatures=[mob("minecraft:cow", 8, 2, 4), mob("minecraft:horse", 4, 2, 4), mob("minecraft:rabbit", 5, 2, 3)],
      tags=WAKE_TAGS + ["c:is_plains", "c:is_floral"])

biome("gall_oak_pasture", "Gall-Oak Pasture", "wake", "forest", "forest", 0.7, 0.7,
      {"grass_color": 0x7FB04F, "foliage_color": 0x5F9A38},
      drop=["trees_birch_and_oak", "patch_sugar_cane", "patch_pumpkin"],
      # Wide old oaks far apart over short, grazed grass (Dynamic Trees' oak, sparse).
      add={VEGETAL: [scatter("pasture_grass", "patch_grass", 8)]},
      creatures=[mob("minecraft:cow", 8, 2, 4), mob("minecraft:sheep", 6, 2, 4), mob("minecraft:pig", 3, 1, 2)],
      tags=WAKE_TAGS + ["minecraft:is_forest", "c:is_forest"])

biome("pinewood_barrens", "Pinewood Barrens", "settling", "taiga", "taiga", 0.35, 0.5,
      {"grass_color": 0x8FA45A, "foliage_color": 0x6E8A44, "sky": 0x84A8E0},
      drop=["trees_taiga", "patch_large_fern", "patch_sugar_cane", "patch_pumpkin"],
      # Open pines on poor sand (Dynamic Trees: Meadow's pines and spruce, sparse), fallen trunks bleached and stripped.
      add={VEGETAL: [landform("barrens_pine_deadfall", 5, shape="log", radius=(3, 5), height=1,
                              body=one("spruce_log"), inner=one("stripped_spruce_log"), inner_chance=0.35,
                              dressing=mix(short_grass=3, dead_bush=1, sweet_berry_bush=1), dressing_chance=0.35)],
           TOP: [ground("pinewood_ground", "pinewood_barrens",
                        [layer(patches(1671, "sand", "coarse_dirt", "grass_block", "podzol", "sand"), 1),
                         layer("sand", (2, 3))])]},
      creatures=[mob("minecraft:rabbit", 6, 2, 3), mob("minecraft:fox", 4, 1, 2), mob("minecraft:wolf", 2, 2, 3)],
      tags=["minecraft:is_taiga", "c:is_taiga", "c:is_tree/coniferous", "c:is_dry/overworld",
            "minecraft:has_structure/mineshaft"])

biome("wild_rice_mere", "Wild Rice Mere", "settling", "swamp", "swamp", 0.7, 0.9,
      {"water": 0x4C7A6A, "water_fog": 0x1A2E28, "grass_color": 0x7FA04E, "foliage_color": 0x6A8C3E},
      drop=["trees_swamp", "flower_swamp", "patch_dead_bush", "patch_sugar_cane_swamp", "patch_pumpkin"],
      # Wide shallow meres on a mud floor, wild rice standing in them (Farmer's Delight's), gathered from a boat.
      add={LOCAL: [landform("rice_mere", 2, shape="bowl", radius=(6, 11), height=(1, 2),
                            body=mix(mud=3, clay=1, dirt=2), inner=one("mud"), fluid=WATER,
                            dressing=mix(exile_wilderness__rush=2, short_grass=3), dressing_chance=0.4)],
           VEGETAL: [scatter("mere_wild_rice", "farmersdelight:patch_wild_rice", 4),
                     scatter("mere_grass", "patch_grass", 4)]},
      creatures=[mob("minecraft:frog", 8, 2, 4)],
      mods={"duckling": [mob("duckling:duck", 8, 2, 4)], "alexsmobs": [mob("alexsmobs:crow", 3, 1, 2)]},
      tags=["c:is_swamp", "c:is_wet/overworld", "c:is_temperate/overworld"],
      water=[mob("minecraft:salmon", 3, 1, 3)])

biome("loess_bluffs", "Loess Bluffs", "settling", "terralith:highlands", "plains", 0.55, 0.4,
      {"grass_color": 0x9CB25E, "foliage_color": 0x84A24A},
      drop=["trees_plains", "patch_sugar_cane", "patch_pumpkin"],
      # Wind-laid silt many blocks deep under the turf, easy to dig and the richest soil to till (Immersive
      # Weathering's silt is the loess: rule 1, one mod per job).
      add={VEGETAL: [scatter("loess_grass", "patch_grass", 6)],
           TOP: [ground("loess_ground", "loess_bluffs",
                        [layer("grass_block", 1), layer("immersive_weathering:silt", (5, 9))])]},
      creatures=[mob("minecraft:rabbit", 6, 2, 3), mob("minecraft:sheep", 4, 2, 3), mob("minecraft:horse", 2, 2, 3)],
      tags=["c:is_plains", "c:is_temperate/overworld", "minecraft:has_structure/mineshaft"])

biome("gorse_common", "Gorse Common", "settling", "terralith:steppe", "plains", 0.4, 0.4,
      {"grass_color": 0x8E9A55, "foliage_color": 0x7A8A44, "sky": 0x86A6D8},
      drop=["trees_plains", "flower_plains", "patch_sugar_cane", "patch_pumpkin"],
      # Open common of low scrub and bracken over thin turf; azalea bushes and dandelion drifts stand in for the gorse
      # and its yellow until the gorse block lands.
      add={VEGETAL: [flowers("common_scrub", mix(azalea=4, dandelion=3, short_grass=2), 40, 3),
                     scatter("common_bracken", "patch_large_fern", 2)],
           TOP: [ground("gorse_ground", "gorse_common",
                        [layer(patches(1672, "grass_block", "coarse_dirt", "grass_block", "podzol"), 1)])]},
      creatures=[mob("minecraft:rabbit", 8, 2, 4), mob("minecraft:sheep", 5, 2, 3)],
      mods={"alexsmobs": [mob("alexsmobs:crow", 4, 1, 2)]},
      tags=["c:is_plains", "c:is_temperate/overworld", "minecraft:has_structure/mineshaft"])
