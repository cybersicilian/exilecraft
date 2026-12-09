# A brick kiln and a blast furnace, built beside you.
gamemode creative @s
fill ~2 ~ ~2 ~4 ~2 ~4 minecraft:bricks hollow
setblock ~3 ~1 ~2 exile_core:kiln_hatch[facing=north]
fill ~-4 ~1 ~2 ~-2 ~3 ~4 minecraft:bricks
fill ~-3 ~1 ~3 ~-3 ~3 ~3 minecraft:air
setblock ~-3 ~ ~3 exile_core:blast_furnace[facing=north]
give @s minecraft:sand 32
give @s exile_core:bellows
give @s minecraft:raw_iron 16
give @s tfmg:coal_coke 32
give @s minecraft:coal 64
give @s tconstruct:flint_and_brick
