# The Travelling Garden (exile_frontier:first_spark/petal_nursery), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/rain_garden
advancement grant @s until exile_frontier:first_spark/rain_garden
exile trial skill all 15
give @s botania:teru_teru_bozu 1
give @s botania:pasture_seeds 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Travelling Garden"}]
