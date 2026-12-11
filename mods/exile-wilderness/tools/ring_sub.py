"""The sub-biomes (#1670, docs/biome-expansion.md 3f), rows of gen_ring_biomes.py's table: Burnt Wood, Windthrow,
Bluebell Wood, Sphagnum Hollow, Wildflower Sward and Berry Heath.

Each is a real biome 64 to 128 blocks across inside its parents, laid by the ring layer's sub-biome blobs
(world/rings/SubBiomes, rings/overworld.json `sub_biomes`), not by a climate slot or slot sharing: palette-only and
in #exile_wilderness:own_slot. One verb each, from blocks the pack has: the Burnt mod's burnt logs (charcoal without a
kiln), the landform feature's windfalls (lumber without felling), Blooming Nature's bluebells (spring nectar, blue
dye), moss over mud (dressings nearer than the Fen), dense vanilla flowers (bees, dyes), Fruits Delight's blueberry and
sweet berry bushes (foraging food). Morels and fireweed stand in as brown mushrooms until the pack has them.
"""
from biomegen import mob
from ringtable import TOP, VEGETAL, biome, column, flowers, ground, landform, layer, mix, one, patches

SUB = ["exile_wilderness:own_slot", "exile_wilderness:sub_biome"]
FOREST = ["minecraft:is_forest", "c:is_forest"]

biome("burnt_wood", "Burnt Wood", None, None, "forest", 0.7, 0.6,
      {"grass_color": 0x7A7A52, "foliage_color": 0x6A6A48},
      drop=["trees_birch_and_oak", "flower_default", "patch_sugar_cane", "patch_pumpkin"],
      # A fire scar: charred snags standing in ash-grey ground, mushrooms coming up in the burn.
      add={VEGETAL: [column("burnt_wood_snags", [((1, 4), "burnt:burnt_log")], 3),
                     flowers("burnt_wood_morels", one("brown_mushroom"), 16, 2)],
           TOP: [ground("burnt_wood_ground", "burnt_wood",
                        [layer(patches(3670, "coarse_dirt", "grass_block", "podzol", "coarse_dirt"), 1)])]},
      creatures=[mob("minecraft:rabbit", 4, 1, 3)],
      tags=SUB + FOREST)

biome("windthrow", "Windthrow", None, None, "forest", 0.7, 0.8,
      {},
      drop=["flower_default", "patch_sugar_cane", "patch_pumpkin"],
      # Trees blown down in a storm: windfalls to saw up where they lie, mossy and full of beetles.
      add={VEGETAL: [landform("windthrow_fall", 1, shape="log", radius=(4, 8), height=(1, 2),
                              body=mix(oak_log=3, birch_log=2), inner=one("moss_block"), inner_chance=0.1,
                              dressing=mix(moss_carpet=3, brown_mushroom=1, fern=1), dressing_chance=0.35)]},
      creatures=[mob("minecraft:rabbit", 4, 1, 3), mob("minecraft:fox", 3, 1, 2)],
      tags=SUB + FOREST)

biome("bluebell_wood", "Bluebell Wood", None, None, "forest", 0.7, 0.8,
      {"grass_color": 0x6A9A55},
      drop=["flower_default", "patch_sugar_cane", "patch_pumpkin"],
      # A spring carpet of bluebells under the trees.
      add={VEGETAL: [flowers("bluebell_carpet", one("bloomingnature:bluebell"), 96, 8)]},
      creatures=[mob("minecraft:rabbit", 4, 1, 3)],
      tags=SUB + FOREST + ["c:is_flower_forest"])

biome("sphagnum_hollow", "Sphagnum Hollow", None, None, "taiga", 0.25, 0.9,
      {"grass_color": 0x5E8A4E, "foliage_color": 0x4E7A44, "water": 0x3D5A5E},
      drop=["patch_sugar_cane", "patch_pumpkin"],
      # A wet hollow of sphagnum over mud.
      add={VEGETAL: [flowers("sphagnum_cushions", mix(moss_carpet=4, fern=1), 64, 5)],
           TOP: [ground("sphagnum_hollow_ground", "sphagnum_hollow",
                        [layer(patches(3673, "moss_block", "mud", "moss_block", "podzol", "moss_block"), 1)])]},
      creatures=[mob("minecraft:frog", 4, 1, 3)],
      tags=SUB + ["minecraft:is_taiga", "c:is_taiga", "c:is_wet/overworld"])

biome("wildflower_sward", "Wildflower Sward", None, None, "plains", 0.8, 0.5,
      {"grass_color": 0x86B85A},
      drop=["patch_sugar_cane", "patch_pumpkin"],
      # Grassland thick with flowers.
      add={VEGETAL: [flowers("sward_flowers", mix(dandelion=3, poppy=3, cornflower=2, oxeye_daisy=3, azure_bluet=2,
                                                  allium=1), 96, 8)]},
      creatures=[mob("minecraft:rabbit", 4, 2, 3), mob("minecraft:sheep", 6, 2, 4)],
      tags=SUB + ["c:is_plains", "c:is_flower_forest"])

biome("berry_heath", "Berry Heath", None, None, "snowy_taiga", -0.3, 0.4,
      {},
      drop=["patch_sugar_cane", "patch_pumpkin", "patch_berry_common"],
      # Low berry scrub under the snow-line spruce: blueberries (the bilberry's stand-in) and sweet berries
      # (lingonberry's).
      add={VEGETAL: [flowers("heath_berries", mix(fruitsdelight__blueberry_bush=3, sweet_berry_bush=2), 48, 4)],
           TOP: [ground("berry_heath_ground", "berry_heath",
                        [layer(patches(3675, "podzol", "grass_block", "coarse_dirt", "podzol"), 1)])]},
      creatures=[mob("minecraft:fox", 4, 1, 2), mob("minecraft:rabbit", 4, 1, 3)],
      tags=SUB + ["minecraft:is_taiga", "c:is_taiga", "c:is_snowy", "c:is_cold/overworld"])
