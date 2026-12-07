# The forge, built beside you: a stone anvil (tier 0), the iron anvil (1) and the steel anvil (2) in a row east,
# a lit campfire to heat on (fire), a lava pit (hot) and a water pit to quench in, west.
# Heat a part on the fire or over the lava, lay it on an anvil, strike its pixels with the hammer, dunk it in the
# water; how long it stays in sets the temper. The vanilla anvil is cut (#2410): a placed one only shows a ghost.
gamemode creative @s
fill ~-4 ~-1 ~-1 ~4 ~-1 ~1 minecraft:stone_bricks
fill ~-4 ~ ~-1 ~4 ~2 ~1 minecraft:air
setblock ~2 ~ ~ minecraft:smooth_stone
setblock ~3 ~ ~ exile_tinkers:iron_anvil
setblock ~4 ~ ~ exile_tinkers:steel_anvil
setblock ~-2 ~ ~ minecraft:campfire[lit=true]
setblock ~-3 ~-1 ~ minecraft:lava
setblock ~-4 ~-1 ~ minecraft:water
give @s tconstruct:sledge_hammer
give @s exile_tinkers:loose_granite 16
give @s minecraft:iron_ingot 16
give @s alloyed:steel_ingot 16
give @s minecraft:copper_ingot 16
