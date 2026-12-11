# Upgraded (exile_core:engineering/upgrade), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:engineering/crank
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s create:hand_crank 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Upgraded"}]
