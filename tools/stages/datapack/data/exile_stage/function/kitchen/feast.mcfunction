# A feast (exile_core:kitchen/feast), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s until exile_core:landfall/table
advancement grant @s until exile_core:kitchen/stove
advancement grant @s until exile_frontier:shards_and_steam/root
exile trial skill all 10
give @s farmersdelight:stove 1
give @s farmersdelight:skillet 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A feast"}]
