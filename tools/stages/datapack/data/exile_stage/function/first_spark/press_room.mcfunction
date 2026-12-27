# The First Edition (exile_frontier:first_spark/press_room), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/courier_disk
advancement grant @s until exile_frontier:first_spark/courier_disk
exile trial skill all 15
give @s computercraft:disk_drive 1
give @s computercraft:disk 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The First Edition"}]
