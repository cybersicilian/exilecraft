# Coal Coke (exile_frontier:tolling_ring/heat), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_core:landfall/copper
exile trial skill all 5
give @s exile_core:crucible 1
give @s minecraft:copper_ingot 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Coal Coke"}]
