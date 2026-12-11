# Iron (exile_core:mining/iron), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:mining/copper
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s minecraft:raw_copper 8
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Iron"}]
