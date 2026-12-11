# Cave Biomes (exile_frontier:shards_and_steam/cave_biomes), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/deep_map
exile trial skill all 10
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Cave Biomes"}]
