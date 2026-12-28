# Follow the Lights (exile_core:landfall/trail_blaze), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/hands
exile trial skill all 1
locate biome minecraft:forest|minecraft:birch_forest|minecraft:flower_forest
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Follow the Lights"}]
