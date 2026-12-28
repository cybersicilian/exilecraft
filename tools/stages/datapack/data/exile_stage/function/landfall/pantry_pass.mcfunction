# Lean Season (exile_core:landfall/pantry_pass), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/pantry_salt
advancement grant @s until exile_core:landfall/pantry_scraps
exile trial skill all 1
give @s exile_core:larder 1
give @s exile_core:landfill 1
give @s exile_core:lined_landfill 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Lean Season"}]
