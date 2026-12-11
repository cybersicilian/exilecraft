# Smeltery (exile_frontier:tolling_ring/smeltery), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/blast
exile trial skill all 5
give @s exile_core:blast_furnace 1
give @s minecraft:iron_ingot 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Smeltery"}]
