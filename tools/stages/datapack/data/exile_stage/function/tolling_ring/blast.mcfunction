# Blast Furnace (exile_frontier:tolling_ring/blast), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/heat
exile trial skill all 5
give @s tfmg:coal_coke 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Blast Furnace"}]
