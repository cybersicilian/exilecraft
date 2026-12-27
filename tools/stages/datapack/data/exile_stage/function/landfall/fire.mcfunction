# Fire (exile_core:landfall/fire), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/stump
advancement grant @s until exile_core:landfall/route_first_tool
exile trial skill all 1
give @s minecraft:stick 4
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Fire"}]
