# Sneakernet (exile_frontier:first_spark/courier_disk), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/computer
advancement grant @s until exile_frontier:first_spark/computer
advancement grant @s until exile_frontier:first_spark/root
exile trial skill all 15
give @s computercraft:computer_normal 1
give @s computercraft:monitor_normal 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Sneakernet"}]
