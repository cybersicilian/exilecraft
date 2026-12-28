# Receiving Dock (exile_frontier:first_spark/receiving_dock), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/parts_wall
advancement grant @s until exile_frontier:first_spark/parts_wall
exile trial skill all 15
give @s storagedrawers:oak_full_drawers_2 1
give @s storagedrawers:oak_full_drawers_4 1
give @s storagedrawers:oak_trim 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Receiving Dock"}]
