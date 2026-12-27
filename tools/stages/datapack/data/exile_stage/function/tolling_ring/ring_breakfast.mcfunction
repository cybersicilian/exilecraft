# Early Shift (exile_frontier:tolling_ring/ring_breakfast), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/stove
advancement grant @s until exile_frontier:tolling_ring/stove
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s farmersdelight:stove 1
give @s farmersdelight:cooking_pot 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Early Shift"}]
