# The bloomery (exile_core:smithing/bloomery), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:smithing/cast
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s exile_core:ingot_mould 1
give @s minecraft:copper_ingot 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The bloomery"}]
