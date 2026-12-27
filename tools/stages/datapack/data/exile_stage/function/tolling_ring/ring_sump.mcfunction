# Below the Waterline (exile_frontier:tolling_ring/ring_sump), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/pipes
advancement grant @s until exile_frontier:tolling_ring/pipes
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s create:mechanical_pump 1
give @s create:fluid_tank 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Below the Waterline"}]
