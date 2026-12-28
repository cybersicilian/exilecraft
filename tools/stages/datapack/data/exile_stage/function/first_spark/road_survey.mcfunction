# Road Survey (exile_frontier:first_spark/road_survey), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/drive_train
advancement grant @s until exile_frontier:first_spark/drive_train
exile trial skill all 15
give @s simulated:throttle_lever 1
give @s simulated:directional_gearshift 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Road Survey"}]
