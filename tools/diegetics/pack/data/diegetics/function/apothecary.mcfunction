# The apothecary, built beside you (3 blocks south): the Alchemy bench, its hub, with a drying rack, an iron cauldron
# and a clay one over lit campfires, and three oak chests of reagents and finishers, all touching. Fill each cauldron with a
# water bucket, then use the bench with an empty hand: it puffs dust at each part and shows what it has.
gamemode creative @s
fill ~1 ~-1 ~3 ~6 ~-1 ~4 minecraft:spruce_planks
fill ~1 ~ ~3 ~6 ~3 ~4 minecraft:air
setblock ~1 ~ ~3 twilightforest:oak_drying_rack
setblock ~2 ~ ~3 exile_core:alchemy_bench
setblock ~3 ~ ~3 minecraft:campfire[lit=true]
setblock ~3 ~1 ~3 exile_core:cauldron
setblock ~4 ~ ~3 exile_core:oak_chest[facing=north]{Items:[{Slot:0b,id:"minecraft:apple",count:16},{Slot:1b,id:"minecraft:sugar",count:16},{Slot:2b,id:"minecraft:red_mushroom",count:16},{Slot:3b,id:"minecraft:sweet_berries",count:16},{Slot:4b,id:"minecraft:allium",count:8},{Slot:5b,id:"minecraft:oxeye_daisy",count:8},{Slot:6b,id:"minecraft:lily_of_the_valley",count:8},{Slot:7b,id:"minecraft:feather",count:16},{Slot:8b,id:"minecraft:egg",count:8}]}
setblock ~4 ~ ~4 exile_core:oak_chest[facing=north]{Items:[{Slot:0b,id:"minecraft:glow_berries",count:16},{Slot:1b,id:"minecraft:wheat",count:16},{Slot:2b,id:"minecraft:kelp",count:16},{Slot:3b,id:"minecraft:sugar_cane",count:16},{Slot:4b,id:"minecraft:cactus",count:8},{Slot:5b,id:"minecraft:spider_eye",count:8},{Slot:6b,id:"minecraft:rabbit_foot",count:4},{Slot:7b,id:"minecraft:nether_wart",count:8},{Slot:8b,id:"minecraft:coal",count:16}]}
setblock ~2 ~ ~4 exile_core:oak_chest[facing=north]{Items:[{Slot:0b,id:"minecraft:honeycomb",count:8},{Slot:1b,id:"minecraft:glowstone_dust",count:8},{Slot:2b,id:"minecraft:gunpowder",count:8},{Slot:3b,id:"minecraft:slime_ball",count:8},{Slot:4b,id:"minecraft:amethyst_shard",count:8},{Slot:5b,id:"exile_core:flask_body",count:8},{Slot:6b,id:"exile_core:alum",count:4},{Slot:7b,id:"minecraft:glass_bottle",count:16},{Slot:8b,id:"minecraft:paper",count:8}]}
setblock ~5 ~ ~3 minecraft:campfire[lit=true]
setblock ~5 ~1 ~3 exile_core:clay_cauldron
give @s exile_core:paddle
give @s exile_core:ladle
give @s exile_core:bellows
give @s exile_core:mortar_and_pestle
give @s minecraft:water_bucket 2
give @s minecraft:glass_bottle 16
give @s exile_core:brew_shelf
