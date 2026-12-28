# The Saw Carriage (exile_core:landfall/yard_crank), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/yard_saw
exile trial skill all 1
give @s exile_core:sawhorse 1
give @s exile_tinkers:saw 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Saw Carriage"}]
