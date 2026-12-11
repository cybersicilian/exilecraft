# Depot and Funnel (exile_core:landfall/depot), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/belt
exile trial skill all 1
give @s create:belt_connector 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Depot and Funnel"}]
