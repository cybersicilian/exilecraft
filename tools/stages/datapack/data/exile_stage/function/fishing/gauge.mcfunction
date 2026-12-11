# Reading the water (exile_core:fishing/gauge), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:fishing/hook
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s tide:fishing_hook 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Reading the water"}]
