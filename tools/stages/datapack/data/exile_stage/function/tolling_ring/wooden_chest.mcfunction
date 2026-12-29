# A Chest for Odds and Ends (exile_frontier:tolling_ring/wooden_chest), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_core:landfall/keep
advancement grant @s until exile_core:landfall/copper
exile trial skill all 5
give @s exile_core:basket 1
give @s exile_core:crucible 1
give @s minecraft:copper_ingot 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Chest for Odds and Ends"}]
