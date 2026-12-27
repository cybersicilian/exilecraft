# The Town Handbook (exile_frontier:first_spark/town_manual), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/press_room
advancement grant @s until exile_frontier:first_spark/press_room
exile trial skill all 15
give @s computercraft:printer 1
give @s computercraft:printed_page 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Town Handbook"}]
