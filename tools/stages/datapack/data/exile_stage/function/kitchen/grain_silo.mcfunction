# The grain silo (exile_core:kitchen/grain_silo), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s until exile_core:landfall/table
advancement grant @s until exile_core:kitchen/cooks_table
advancement grant @s until exile_frontier:shards_and_steam/root
exile trial skill all 10
give @s exile_core:cooks_table 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The grain silo"}]
