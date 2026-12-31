# Clambake (exile_core:landfall/fieldwork_clambake), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/fieldwork_tideline
exile trial skill all 1
give @s crabbersdelight:clam 1
give @s crabbersdelight:raw_clam_meat 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Clambake"}]
