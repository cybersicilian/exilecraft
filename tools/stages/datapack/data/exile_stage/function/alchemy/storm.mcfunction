# A bottled storm (exile_core:alchemy/storm), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:alchemy/flask
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s exile_core:flask 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A bottled storm"}]
