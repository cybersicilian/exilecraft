# The Shard Patrol (exile_frontier:shards_and_steam/ward_patrol), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/ward_perimeter
advancement grant @s until exile_frontier:shards_and_steam/ward_perimeter
exile trial skill all 10
give @s minecraft:iron_door 1
give @s minecraft:bell 1
give @s exile_core:chime_lily 1
summon exile_frontier:shardling ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Shard Patrol"}]
