# Power Across the Yard (exile_frontier:first_spark/overhead), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/wiring
advancement grant @s until exile_frontier:first_spark/spark
advancement grant @s until exile_frontier:first_spark/magnet
exile trial skill all 15
give @s createaddition:capacitor 1
give @s immersiveengineering:connector_lv 1
give @s alexscaves:scarlet_magnet 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Power Across the Yard"}]
