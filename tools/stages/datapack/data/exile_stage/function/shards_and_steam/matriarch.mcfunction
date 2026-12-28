# The Splinter Matriarch (exile_frontier:shards_and_steam/matriarch), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/steam
advancement grant @s until exile_frontier:shards_and_steam/route_bellbronze
advancement grant @s until exile_frontier:shards_and_steam/route_precision
advancement grant @s until exile_frontier:shards_and_steam/route_steam
advancement grant @s until exile_frontier:shards_and_steam/route_arm
advancement grant @s until exile_frontier:shards_and_steam/route_ejector
advancement grant @s until exile_frontier:shards_and_steam/route_battery
advancement grant @s until exile_frontier:shards_and_steam/route_grey
advancement grant @s until exile_frontier:shards_and_steam/route_cupel
advancement grant @s until exile_frontier:shards_and_steam/route_cave_map
advancement grant @s until exile_frontier:shards_and_steam/route_conduit
advancement grant @s until exile_frontier:shards_and_steam/route_feast
advancement grant @s until exile_frontier:shards_and_steam/route_mercury
advancement grant @s until exile_frontier:shards_and_steam/route_tome
advancement grant @s until exile_frontier:shards_and_steam/route_ward
advancement grant @s until exile_frontier:shards_and_steam/route_ranged
advancement grant @s until exile_frontier:shards_and_steam/route_hearts
exile trial skill all 10
give @s create:fluid_tank 1
give @s create:steam_engine 1
give @s create:steam_engine 2
exile boss splinter_matriarch trial
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Splinter Matriarch"}]
