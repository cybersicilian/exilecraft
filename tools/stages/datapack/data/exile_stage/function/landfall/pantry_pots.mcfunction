# The Cook’s Commission (exile_core:landfall/pantry_pots), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/pantry_counter
exile trial skill all 1
give @s exile_core:prep_table 1
give @s exile_core:cooks_table 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Cook\u2019s Commission"}]
