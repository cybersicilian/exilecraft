"""The Frontier, Hardlands and Outlands' nine ring biomes (#1663, docs/biome-expansion.md 3b), rows of
gen_ring_biomes.py's table.

Frontier: Tepui, Termite Savanna, Cactus Forest, Cork Dehesa. Hardlands: Polygon Tundra, Lichen Woodland, Outwash
Plain. Outlands: Obsidian Flows, Titan's Rest. Each is palette-only on its `like` ground (rings/overworld.json
slot_sharing.like), its temperature and rainfall near that ground's so slot sharing deals it in (ClimateMatch). Every
one reuses the pack before adding a block (design call 21): Wilder Nature's termite mound, Dynamic Trees Plus' saguaro,
Blooming Nature's prickly pear (cochineal's host, #1533), Immersive Weathering's permafrost and Fossils Legacy's
permafrost ore, Alpine Whispers' reindeer, vanilla bone and basalt. Trees are Dynamic Trees' (exile-core
trees/exile_core/world_gen/default.json). What is still to come has its own issue: cork oak #3269, reindeer lichen
#3270, rock flour #3271, black opal and the other pebbles #3272, the tar pits #3273, termite clay #3274 and tepui
endemics #3275. Until then each biome's ground stands in (docs/biomes.md "The far rings' nine: as built").
"""
from biomegen import i, mob
from ringtable import LOCAL, TOP, VEGETAL, WATER, biome, column, flowers, ground, landform, layer, mix, one, patches, scatter

LAVA = {"Name": "minecraft:lava", "Properties": {"level": "0"}}
HOT = ["c:is_hot/overworld", "c:is_dry/overworld"]
COLD = ["c:is_cold/overworld", "minecraft:spawns_snow_foxes", "minecraft:spawns_white_rabbits"]

# ---- Frontier -----------------------------------------------------------------------------------------------------
biome("tepui", "Tepui", "frontier", "terralith:jungle_mountains", "jungle", 0.9, 0.9,
      {"fog": 0xC8D6CE, "grass_color": 0x4FA85A, "foliage_color": 0x3E9A48, "water": 0x3FA9B0, "water_fog": 0x0F3E42},
      drop=["bamboo_light", "patch_sugar_cane", "patch_pumpkin", "patch_melon"],
      # Sheer sandstone table mountains (landform columns) whose flat, mossy tops carry what grows nowhere below:
      # Bird of Paradise (bloomingnature:bird_of_paradise) and Flutter (alexsmobs:flutter) are endemic to the moss
      # caps (#3275; Flutter removed from lush caves by tepui_endemic_flutter.json).
      add={LOCAL: [landform("tepui_table", 5, site="tepui", shape="column", radius=(5, 9), height=(14, 28),
                            body=mix(sandstone=4, smooth_sandstone=1, create__limestone=1), inner=one("moss_block"),
                            inner_chance=0.85, dressing=mix(lily_of_the_valley=1, fern=3, moss_carpet=4, short_grass=2),
                            dressing_chance=0.5,
                            specimens={"minecraft:moss_block": ["bloomingnature:bird_of_paradise"]},
                            specimen_chance=0.06,
                            critters=["alexsmobs:flutter"], critter_chance=0.5)],
           # Pitcher plants (two blocks tall, so vanilla simple_block places them, not the landform's dressing).
           VEGETAL: [scatter("tepui_grass", "patch_grass_jungle", 6), flowers("tepui_pitchers", one("pitcher_plant"), 12, 1)],
           TOP: [ground("tepui_ground", "tepui",
                        [layer(patches(1673, "grass_block", "moss_block", "grass_block", "coarse_dirt"), 1)],
                        strata=(40, 1, [("sandstone", 4), ("smooth_sandstone", 1), ("sandstone", 3),
                                        ("create:limestone", 1)]))]},
      creatures=[mob("minecraft:parrot", 8, 1, 2), mob("minecraft:ocelot", 2, 1, 1),
                 mob("exile_wilderness:tree_frog", 8, 1, 3)],
      mods={"alexsmobs": [mob("alexsmobs:toucan", 6, 1, 2), mob("alexsmobs:capuchin_monkey", 4, 2, 3)]},
      tags=["minecraft:is_jungle", "c:is_jungle", "c:is_wet/overworld", "c:is_hot/overworld"],
      water=[mob("minecraft:tropical_fish", 4, 2, 4)])

biome("termite_savanna", "Termite Savanna", "frontier", "bloomingnature:baobab_savanna", "savanna", 1.3, 0.05,
      {"grass_color": 0xBFB55A, "foliage_color": 0xAEA74A, "sky": 0x86B2E8},
      drop=["trees_savanna", "patch_sugar_cane", "patch_pumpkin"],
      # Cathedral mounds of baked red clay (terracotta) over a dry grassland, a live Wilder Nature termite mound in the
      # crown of some: the termites work it, and the clay is the kiln's best lining (#3274).
      add={LOCAL: [landform("termite_cathedral", 2, shape="column", radius=(1, 3), height=(3, 7),
                            body=mix(terracotta=3, red_terracotta=1, packed_mud=1), inner=one("wildernature:termite_mound"),
                            inner_chance=0.3, dressing=mix(short_grass=3, dead_bush=1), dressing_chance=0.3)],
           VEGETAL: [scatter("termite_tall_grass", "patch_tall_grass", 6), scatter("termite_grass", "patch_grass", 8)],
           TOP: [ground("termite_ground", "termite_savanna",
                        [layer(patches(1674, "grass_block", "coarse_dirt", "grass_block", "red_sand"), 1),
                         layer("terracotta", (1, 2))])]},
      creatures=[mob("minecraft:horse", 4, 2, 4), mob("minecraft:armadillo", 6, 1, 2)],
      mods={"wildernature": [mob("wildernature:termite", 10, 2, 4)],
            "alexsmobs": [mob("alexsmobs:gazelle", 8, 3, 6), mob("alexsmobs:warthog", 5, 1, 3)],
            "naturalist": [mob("naturalist:zebra", 6, 2, 5), mob("naturalist:giraffe", 3, 1, 3)]},
      tags=["minecraft:is_savanna", "c:is_savanna"] + HOT, precipitation=False)

biome("cactus_forest", "Cactus Forest", "frontier", "savanna_plateau", "desert", 1.6, 0.0,
      {"grass_color": 0xB9B06A, "foliage_color": 0xA8A05A, "sky": 0x8EBCEC},
      drop=["desert_well", "patch_sugar_cane_desert", "patch_pumpkin", "patch_cactus_desert", "fossil_upper"],
      # Saguaro standing thick (Dynamic Trees Plus, its own rows) and prickly pear between them (Blooming Nature's,
      # cochineal's host, #1533) on gravelly sand; dead bush and dry grass.
      add={VEGETAL: [flowers("cactus_pear", mix(bloomingnature__prickly_pear_cactus=3, dead_bush=2), 24, 4)],
           TOP: [ground("cactus_ground", "cactus_forest",
                        [layer(patches(1675, "sand", "coarse_dirt", "sand", "gravel", "sand"), 1),
                         layer("sand", (2, 3)), layer("sandstone", 3)])]},
      creatures=[mob("minecraft:rabbit", 4, 1, 2), mob("minecraft:armadillo", 4, 1, 2)],
      mods={"alexsmobs": [mob("alexsmobs:roadrunner", 6, 1, 2), mob("alexsmobs:rattlesnake", 5, 1, 1)],
            "naturalist": [mob("naturalist:lizard", 6, 1, 2), mob("naturalist:vulture", 3, 1, 2)]},
      tags=["c:is_desert", "c:is_sandy"] + HOT, precipitation=False)

biome("cork_dehesa", "Cork Dehesa", "frontier", "terralith:hot_shrubland", "savanna", 0.9, 0.35,
      {"grass_color": 0xA9B25A, "foliage_color": 0x7E9440, "sky": 0x84B0E6},
      drop=["trees_savanna", "patch_sugar_cane", "patch_pumpkin"],
      # Open wood pasture: wide oaks far apart (Dynamic Trees; the cork oak is #3269) over grazed grass and
      # summer flowers; pigs on the acorns, sheep.
      add={VEGETAL: [scatter("dehesa_grass", "patch_grass", 10),
                     flowers("dehesa_flowers", mix(poppy=3, cornflower=1, allium=1, short_grass=4), 24, 2)]},
      creatures=[mob("minecraft:pig", 8, 2, 4), mob("minecraft:sheep", 6, 2, 4), mob("minecraft:cow", 3, 1, 3)],
      mods={"naturalist": [mob("naturalist:boar", 4, 1, 3), mob("naturalist:deer", 3, 1, 2)]},
      tags=["minecraft:is_savanna", "c:is_savanna", "c:is_dry/overworld", "c:is_temperate/overworld"])

# ---- Hardlands ----------------------------------------------------------------------------------------------------
biome("polygon_tundra", "Polygon Tundra", "hardlands", "terralith:steppe", "snowy_plains", 0.2, 0.3,
      {"grass_color": 0x8C9A6A, "foliage_color": 0x7A8A5C, "sky": 0x80A8E2},
      drop=["trees_snowy", "flower_default", "patch_sugar_cane", "patch_pumpkin"],
      # Patterned ground: gravel-edged polygons of tundra turf (fine noise) over Immersive Weathering's permafrost; Fossils
      # Legacy's permafrost ore (its frozen remains) is placed here as in the Tusk Steppe (datapacks/exile-ores).
      add={TOP: [ground("polygon_ground", "polygon_tundra",
                        [layer(patches(1676, "gravel", "grass_block", "coarse_dirt", "grass_block", "gravel", scale=0.22), 1),
                         layer("immersive_weathering:permafrost", (3, 6))])]},
      creatures=[mob("minecraft:rabbit", 5, 2, 3), mob("minecraft:fox", 3, 1, 2), mob("minecraft:polar_bear", 1, 1, 1)],
      mods={"alpinewhispers": [mob("alpinewhispers:reindeer", 6, 2, 5)]},
      tags=COLD + ["c:is_plains", "c:is_dry/overworld"])

biome("lichen_woodland", "Lichen Woodland", "hardlands", "taiga", "snowy_taiga", 0.2, 0.5,
      {"grass_color": 0x7E8F6A, "foliage_color": 0x5E7A54, "sky": 0x7FA3DE},
      drop=["trees_taiga", "patch_sugar_cane", "patch_pumpkin", "patch_berry_rare"],
      # Open spruce far apart (Dynamic Trees, sparse) over pale reindeer lichen ground (#3270); reindeer graze it.
      add={VEGETAL: [flowers("lichen_mat", mix(exile_wilderness__reindeer_lichen=4, short_grass=1), 32, 4)],
           TOP: [ground("lichen_ground", "lichen_woodland",
                        [layer(patches(1677, "podzol", "moss_block", "coarse_dirt", "moss_block", "podzol"), 1)])]},
      creatures=[mob("minecraft:wolf", 4, 2, 4), mob("minecraft:fox", 4, 1, 2), mob("minecraft:rabbit", 4, 2, 3)],
      mods={"alpinewhispers": [mob("alpinewhispers:reindeer", 10, 3, 6)]},
      tags=COLD + ["minecraft:is_taiga", "c:is_taiga", "c:is_tree/coniferous"])

biome("outwash_plain", "Outwash Plain", "hardlands", "taiga", "snowy_plains", 0.2, 0.6,
      {"water": 0x7FB4C4, "water_fog": 0x2E4A54, "grass_color": 0x8A9A72, "foliage_color": 0x76886A},
      drop=["trees_snowy", "flower_default", "patch_sugar_cane", "patch_pumpkin"],
      # Braided glacial streams (shallow bowls, often) over gravel bars and sand, milky with rock flour; a pebble of the
      # mountains' Imperial Topaz in the gravel (Exile Core specimens, gen_ring_biomes.py).
      add={LOCAL: [landform("outwash_braid", 1, shape="bowl", radius=(4, 9), height=1, body=mix(gravel=3, sand=1),
                            inner=mix(gravel=2, sand=1, clay=1), fluid=WATER)],
           TOP: [ground("outwash_ground", "outwash_plain",
                        [layer(patches(1678, "gravel", "sand", "gravel", "coarse_dirt", "gravel"), 1),
                         layer("gravel", (2, 4))])]},
      creatures=[mob("minecraft:rabbit", 4, 1, 2), mob("minecraft:fox", 2, 1, 2)],
      mods={"alpinewhispers": [mob("alpinewhispers:reindeer", 4, 2, 4)]},
      tags=COLD + ["c:is_plains", "c:is_wet/overworld"],
      water=[mob("minecraft:salmon", 4, 1, 3)])

# ---- Outlands -----------------------------------------------------------------------------------------------------
biome("obsidian_flows", "Obsidian Flows", "outlands", "terralith:volcanic_crater", "badlands", 1.0, 0.0,
      {"sky": 0x8E8A92, "fog": 0x6E6A70, "grass_color": 0x7A7A5A, "foliage_color": 0x6A6A4A},
      drop=["patch_sugar_cane_badlands", "patch_pumpkin", "patch_cactus_decorated", "patch_grass_badlands"],
      # Fresh flows of basalt and blackstone, glassy obsidian in patches; skylights (shafts) open on lava tubes with lava
      # at their foot, and magma vents through a basalt crust. The Collapsed Kingdom (Act 7) stands in it.
      add={LOCAL: [landform("flows_skylight", 4, site="lava_skylight", shape="shaft", radius=(2, 4), height=(10, 18),
                            body=mix(basalt=3, blackstone=2), inner=one("smooth_basalt"), fluid=LAVA),
                   landform("flows_vents", 3, shape="vents", radius=(4, 8), height=1, body=mix(basalt=3, smooth_basalt=1),
                            inner=one("magma_block"), inner_chance=0.08)],
           TOP: [ground("flows_ground", "obsidian_flows",
                        [layer(patches(1679, "basalt", "blackstone", "obsidian", "smooth_basalt", "basalt", "tuff"), 1),
                         layer(patches(1680, "blackstone", "basalt", "smooth_basalt"), (3, 5))], clear=True)]},
      creatures=[],
      mods={"naturalist": [mob("naturalist:vulture", 3, 1, 2)]},
      tags=HOT, precipitation=False)

biome("titans_rest", "Titan's Rest", "outlands", "terralith:arid_highlands", "desert", 1.2, 0.0,
      {"sky": 0x9CC0EE, "fog": 0xE4E0D4, "grass_color": 0xC8C0A0, "foliage_color": 0xB8B090},
      drop=["desert_well", "flower_default", "patch_grass_badlands", "patch_sugar_cane_desert", "patch_pumpkin",
            "patch_cactus_desert"],
      # A white pan (calcite and diorite crust over sand) strewn with the bones of giants: fallen femurs and standing
      # ribs of bone block, with worldgen-only opalised bone inside holding rough black opal (#3272).
      add={LOCAL: [landform("titan_femur", 3, site="titan_bones", shape="log", radius=(5, 9), height=(2, 3),
                            body=one("bone_block"), inner=one(i("opalised_bone")), inner_chance=0.12)],
           VEGETAL: [column("titan_rib", [((1, 3), "minecraft:bone_block"), (1, i("opalised_bone")),
                                          ((2, 5), "minecraft:bone_block")], (0, 1))],
           TOP: [ground("titans_ground", "titans_rest",
                        [layer(patches(1681, "calcite", "diorite", "calcite", "sand", "calcite"), 1), layer("sand", 2),
                         layer("sandstone", 3)], clear=True)]},
      creatures=[],
      mods={"naturalist": [mob("naturalist:vulture", 5, 1, 3)]},
      tags=["c:is_desert"] + HOT, precipitation=False)
