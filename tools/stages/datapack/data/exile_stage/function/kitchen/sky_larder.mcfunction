# The sky's larder (exile_core:kitchen/sky_larder), act 5
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
exile flag set boss/foundry_keeper
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s from exile_frontier:foundry_keeper/root
advancement grant @s until exile_core:landfall/table
advancement grant @s until exile_core:kitchen/feast
advancement grant @s until exile_frontier:slag_regent/root
exile trial skill all 30
give @s farmersdelight:roast_chicken_block 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The sky's larder"}]
