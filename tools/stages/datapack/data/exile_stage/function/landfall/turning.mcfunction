# The Wheel Turns (exile_core:landfall/turning), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/copper
advancement grant @s until exile_core:landfall/clay
advancement grant @s until exile_core:landfall/copper
advancement grant @s until exile_core:landfall/glide
exile trial skill all 1
give @s exile_core:crucible 1
give @s minecraft:copper_ingot 1
give @s minecraft:clay_ball 4
give @s exile_core:pit_kiln 1
give @s exile_core:crock 1
give @s paraglider:paraglider 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Wheel Turns"}]
