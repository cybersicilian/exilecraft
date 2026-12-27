# Supper at Harvest (exile_core:landfall/field_season), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/field_lambs
advancement grant @s until exile_core:landfall/field_garden
exile trial skill all 1
give @s minecraft:egg 1
give @s exile_core:olla 2
give @s minecraft:composter 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Supper at Harvest"}]
