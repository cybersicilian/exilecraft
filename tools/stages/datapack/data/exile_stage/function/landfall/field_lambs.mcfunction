# The Barnyard (exile_core:landfall/field_lambs), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/field_turn
exile trial skill all 1
give @s minecraft:wheat 6
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Barnyard"}]
