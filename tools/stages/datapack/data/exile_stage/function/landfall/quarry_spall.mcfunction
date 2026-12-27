# Break the Ore (exile_core:landfall/quarry_spall), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/quarry_coal
exile trial skill all 1
give @s exile_core:loose_coal 1
give @s minecraft:coal 4
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Break the Ore"}]
