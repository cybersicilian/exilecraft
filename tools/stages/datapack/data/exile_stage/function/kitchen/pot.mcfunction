# The pot (exile_core:kitchen/pot), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:landfall/table
advancement grant @s until exile_core:kitchen/stove
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s farmersdelight:stove 1
give @s farmersdelight:skillet 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The pot"}]
