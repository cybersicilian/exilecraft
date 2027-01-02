# The forge, built beside you: a stone anvil (tier 0), a Tinkers anvil (tier by metal) in a row east,
# a lit campfire to heat on (fire), a lava pit (hot) and a water pit to quench in, west.
# Heat a part on the fire or over the lava, lay it on an anvil, strike its pixels with the hammer, dunk it in the
# water. Heat on entry sets the temper. The vanilla anvil is cut (#2410): a placed one only shows a ghost.
gamemode creative @s
fill ~-4 ~-1 ~-1 ~4 ~-1 ~1 minecraft:stone_bricks
fill ~-4 ~ ~-1 ~4 ~2 ~1 minecraft:air
setblock ~2 ~ ~ minecraft:smooth_stone
setblock ~3 ~ ~ tconstruct:tinkers_anvil
setblock ~4 ~ ~ tconstruct:tinkers_anvil{Material:"tconstruct:steel"}
setblock ~-2 ~ ~ minecraft:campfire[lit=true]
setblock ~-3 ~-1 ~ minecraft:lava
setblock ~-1 ~-1 ~ minecraft:water
give @s tconstruct:sledge_hammer
give @s exile_tinkers:loose_granite 16
give @s minecraft:iron_ingot 16
give @s alloyed:steel_ingot 16
give @s minecraft:copper_ingot 16
give @s exile_tinkers:tongs
tellraw @s {"text":"Put tongs in your offhand. Hold Use with steel at the fire until it flares. Use the far steel anvil, then hammer the chalk marks and quench the glowing part in water.","color":"aqua"}
