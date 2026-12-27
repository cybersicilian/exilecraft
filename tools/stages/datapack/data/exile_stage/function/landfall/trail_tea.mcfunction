# Tea Before the Climb (exile_core:landfall/trail_tea), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/trail_press
exile trial skill all 1
give @s exile_core:yarrow 1
give @s exile_core:meadowsweet 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Tea Before the Climb"}]
