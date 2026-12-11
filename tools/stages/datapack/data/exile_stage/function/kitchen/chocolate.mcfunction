# Chocolate (exile_core:kitchen/chocolate), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s until exile_core:landfall/table
advancement grant @s until exile_core:kitchen/feast
advancement grant @s until exile_frontier:first_spark/root
exile trial skill all 15
give @s farmersdelight:roast_chicken_block 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Chocolate"}]
