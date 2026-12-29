# A Place at the Table (exile_core:landfall/home_low_table), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/frame
exile trial skill all 1
give @s exile_core:wooden_frame 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Place at the Table"}]
