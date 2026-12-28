# Raptor Crossing (exile_frontier:shards_and_steam/amber_hunt), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/amber_pool
advancement grant @s until exile_frontier:shards_and_steam/amber_pool
exile trial skill all 10
give @s alexscaves:trilocaris_bucket 1
give @s minecraft:glass 8
give @s alexscaves:limestone_slab 4
summon alexscaves:vallumraptor ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Raptor Crossing"}]
