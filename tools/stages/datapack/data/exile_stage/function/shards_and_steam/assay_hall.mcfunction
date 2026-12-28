# The Exchange Opens (exile_frontier:shards_and_steam/assay_hall), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/assay_lock
advancement grant @s until exile_frontier:shards_and_steam/assay_lock
exile trial skill all 10
give @s exile_core:silver_bars 4
give @s minecraft:tinted_glass 2
give @s minecraft:iron_door 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Exchange Opens"}]
