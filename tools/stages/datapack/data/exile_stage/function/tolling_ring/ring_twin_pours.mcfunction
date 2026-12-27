# Two Streams (exile_frontier:tolling_ring/ring_twin_pours), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/smeltery
advancement grant @s until exile_frontier:tolling_ring/smeltery
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s tconstruct:smeltery_controller 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Two Streams"}]
