# Under a Clay Seal (exile_core:landfall/pantry_scraps), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/pantry_row
exile trial skill all 1
give @s exile_core:storage_jar 2
give @s exile_core:crock 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Under a Clay Seal"}]
