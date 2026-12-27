# Last Sitting (exile_frontier:shards_and_steam/rice_supper), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/rice_service
advancement grant @s until exile_frontier:shards_and_steam/rice_service
exile trial skill all 10
exile trial skill cooking 14
give @s wok_and_bowl:rattan_table 1
give @s wok_and_bowl:rattan_chair 4
give @s wok_and_bowl:paper_lantern 2
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Last Sitting"}]
