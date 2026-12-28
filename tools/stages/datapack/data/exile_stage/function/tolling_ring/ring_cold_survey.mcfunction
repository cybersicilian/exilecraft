# Cold Water (exile_frontier:tolling_ring/ring_cold_survey), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_warm_survey
advancement grant @s until exile_frontier:tolling_ring/ring_warm_survey
exile trial skill all 5
give @s tide:climate_gauge 1
give @s tide:bluegill 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Cold Water"}]
