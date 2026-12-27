# Crushed Ore (exile_frontier:tolling_ring/crushing), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/crushing_wheels
exile trial skill all 5
give @s create:crushing_wheel 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Crushed Ore"}]
