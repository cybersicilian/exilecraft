# Quarry Hoist (exile_frontier:tolling_ring/ring_hoist), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/brass
advancement grant @s until exile_frontier:tolling_ring/brass
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s create:blaze_burner 1
give @s create:mechanical_mixer 1
give @s create:brass_ingot 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Quarry Hoist"}]
