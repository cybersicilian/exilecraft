# The Turning Floor (exile_core:landfall/mill_loft), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/mill_ratio
exile trial skill all 1
give @s create:large_cogwheel 1
give @s create:cogwheel 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Turning Floor"}]
