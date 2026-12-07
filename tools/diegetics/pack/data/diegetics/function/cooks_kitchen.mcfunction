# A kitchen, built beside you (3 blocks north): the Cook's Table with a stove and pot, an oven, a lit campfire, the
# smoking station, an ice block, a prep table, a cutting board, a keg, a cheese cask and a chest of ingredients, all
# touching it or a block that does. Use the table to stand up the dishes this kitchen can make; pick one to cook it.
# Break a part and use the table again to see what changes. (The vanilla furnace and smoker are cut, #2409.)
gamemode creative @s
fill ~1 ~-1 ~-4 ~6 ~-1 ~-3 minecraft:spruce_planks
fill ~1 ~ ~-4 ~6 ~3 ~-3 minecraft:air
setblock ~2 ~ ~-3 exile_core:cooks_table
setblock ~1 ~ ~-3 farmersdelight:stove
setblock ~1 ~1 ~-3 farmersdelight:cooking_pot
setblock ~3 ~ ~-3 culturaldelights:oven
setblock ~4 ~ ~-3 minecraft:campfire[lit=true]
setblock ~5 ~ ~-3 smoker:smoking_station
setblock ~6 ~ ~-3 minecraft:packed_ice
setblock ~1 ~ ~-4 farmersdelight:cutting_board
setblock ~2 ~ ~-4 exile_core:prep_table
setblock ~3 ~ ~-4 minecraft:chest[facing=south]{Items:[{Slot:0b,id:"minecraft:wheat",count:32},{Slot:1b,id:"minecraft:cocoa_beans",count:8},{Slot:2b,id:"minecraft:potato",count:8},{Slot:3b,id:"minecraft:beef",count:8},{Slot:4b,id:"minecraft:porkchop",count:8},{Slot:5b,id:"minecraft:cod",count:8},{Slot:6b,id:"minecraft:bowl",count:16},{Slot:7b,id:"minecraft:brown_mushroom",count:8},{Slot:8b,id:"minecraft:red_mushroom",count:8},{Slot:9b,id:"minecraft:beetroot",count:12},{Slot:10b,id:"minecraft:pumpkin",count:2},{Slot:11b,id:"minecraft:sugar",count:8},{Slot:12b,id:"minecraft:egg",count:8},{Slot:13b,id:"minecraft:carrot",count:8},{Slot:14b,id:"minecraft:cooked_rabbit",count:2},{Slot:15b,id:"minecraft:milk_bucket",count:1},{Slot:16b,id:"minecraft:milk_bucket",count:1},{Slot:17b,id:"minecraft:milk_bucket",count:1},{Slot:18b,id:"farmersdelight:tomato",count:8},{Slot:19b,id:"farmersdelight:onion",count:8},{Slot:20b,id:"farmersdelight:cabbage",count:8},{Slot:21b,id:"farmersdelight:rice",count:8},{Slot:22b,id:"minecraft:chicken",count:8},{Slot:23b,id:"minecraft:salmon",count:8},{Slot:24b,id:"minecraft:coal",count:16},{Slot:25b,id:"minecraft:oak_log",count:16}]}
setblock ~4 ~ ~-4 brewinandchewin:keg
setblock ~5 ~ ~-4 expandeddelight:cheese_cask
give @s exile_core:mortar_and_pestle
give @s minecraft:water_bucket 2
give @s tconstruct:flint_and_brick
