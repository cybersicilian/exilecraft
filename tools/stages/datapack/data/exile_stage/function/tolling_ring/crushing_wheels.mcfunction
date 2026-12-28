# Crushing Wheels (exile_frontier:tolling_ring/crushing_wheels), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/wire
exile trial skill all 5
give @s createaddition:rolling_mill 1
give @s createaddition:copper_wire 4
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Crushing Wheels"}]
