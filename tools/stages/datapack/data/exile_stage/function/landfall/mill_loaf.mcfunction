# Baked on the Coals (exile_core:landfall/mill_loaf), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/flour
exile trial skill all 1
give @s create:wheat_flour 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Baked on the Coals"}]
