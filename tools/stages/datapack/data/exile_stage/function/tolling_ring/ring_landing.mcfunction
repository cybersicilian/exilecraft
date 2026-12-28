# Meet at the Landing (exile_frontier:tolling_ring/ring_landing), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_traverse
advancement grant @s until exile_frontier:tolling_ring/ring_traverse
exile trial skill all 5
give @s create:gantry_shaft 4
give @s create:gantry_carriage 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Meet at the Landing"}]
