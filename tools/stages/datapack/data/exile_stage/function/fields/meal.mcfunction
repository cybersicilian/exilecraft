# Feed the Next Crop (exile_core:fields/meal), act 0
gamemode survival @s
advancement grant @s until exile_core:fields/compost
exile trial skill all 1
give @s minecraft:composter 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Feed the Next Crop"}]
