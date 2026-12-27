# Read the Shaft (exile_frontier:shards_and_steam/engine_dials), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/steam
advancement grant @s until exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/steam
exile trial skill all 10
give @s create:fluid_tank 1
give @s create:steam_engine 1
give @s create:steam_engine 2
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Read the Shaft"}]
