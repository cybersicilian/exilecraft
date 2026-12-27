# Powder Room (exile_frontier:first_spark/powder_room), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/bronze_gun
advancement grant @s until exile_frontier:first_spark/bronze_gun
exile trial skill all 15
give @s createbigcannons:cannon_drill 1
give @s createbigcannons:bronze_cannon_barrel 1
give @s createbigcannons:bronze_cannon_chamber 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Powder Room"}]
