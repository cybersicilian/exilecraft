# Recovery Station (exile_frontier:tolling_ring/ring_recovery), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_gate
advancement grant @s until exile_frontier:tolling_ring/ring_gate
exile trial skill all 5
give @s create:brass_door 1
give @s create:brass_bars 2
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Recovery Station"}]
