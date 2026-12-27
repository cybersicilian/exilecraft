# Keep the Mill Running (exile_frontier:tolling_ring/ring_switchboard), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_parallel
advancement grant @s until exile_frontier:tolling_ring/ring_parallel
exile trial skill all 5
give @s create:encased_chain_drive 2
give @s create:speedometer 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Keep the Mill Running"}]
