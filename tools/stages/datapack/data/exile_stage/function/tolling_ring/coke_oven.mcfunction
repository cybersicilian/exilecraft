# Coke Oven (exile_frontier:tolling_ring/coke_oven), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/coke
exile trial skill all 5
give @s tfmg:cast_iron_ingot 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Coke Oven"}]
