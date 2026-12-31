# At Low Tide (exile_core:landfall/fieldwork_tideline), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/fire
advancement grant @s until exile_core:landfall/root
exile trial skill all 1
give @s exile_core:bow_drill 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"At Low Tide"}]
