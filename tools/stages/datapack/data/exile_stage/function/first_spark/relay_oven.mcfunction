# The Night Shift (exile_frontier:first_spark/relay_oven), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/wire_kiln
advancement grant @s until exile_frontier:first_spark/wire_kiln
advancement grant @s until exile_frontier:first_spark/machine_kitchen
exile trial skill all 15
give @s exile_core:electric_heater 1
give @s create:basin 1
give @s create:mechanical_mixer 1
give @s create:spout 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Night Shift"}]
