# Guard the Wall (exile_frontier:first_spark/gun_watch), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/powder_room
advancement grant @s until exile_frontier:first_spark/powder_room
exile trial skill all 15
give @s exile_core:munitions_rack 1
give @s createbigcannons:shot_balls 1
give @s createbigcannons:bag_of_grapeshot 1
give @s createbigcannons:cannon_loader 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Guard the Wall"}]
