# Return the Bucket (exile_frontier:tolling_ring/ring_decant), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_isolate
advancement grant @s until exile_frontier:tolling_ring/ring_isolate
exile trial skill all 5
give @s create:fluid_valve 1
give @s create:hand_crank 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Return the Bucket"}]
