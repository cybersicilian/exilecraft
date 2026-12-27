# Across the Pit (exile_frontier:tolling_ring/ring_traverse), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_hoist
advancement grant @s until exile_frontier:tolling_ring/ring_hoist
exile trial skill all 5
give @s create:rope_pulley 1
give @s create:super_glue 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Across the Pit"}]
