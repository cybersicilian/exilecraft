# Splitting the Belt (exile_frontier:shards_and_steam/tunnel), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/arm
exile trial skill all 10
give @s create:mechanical_arm 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Splitting the Belt"}]
