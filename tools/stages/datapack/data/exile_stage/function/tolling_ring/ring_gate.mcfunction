# A Gate for the Watch (exile_frontier:tolling_ring/ring_gate), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_stage
advancement grant @s until exile_frontier:tolling_ring/ring_stage
exile trial skill all 5
give @s create:brass_ladder 3
give @s create:brass_scaffolding 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Gate for the Watch"}]
