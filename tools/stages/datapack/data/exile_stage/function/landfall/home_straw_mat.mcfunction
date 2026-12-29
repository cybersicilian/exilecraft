# Leave the Mud Outside (exile_core:landfall/home_straw_mat), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/weave
exile trial skill all 1
give @s exile_core:woven_panel 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Leave the Mud Outside"}]
