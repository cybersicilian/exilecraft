# The Winter Granary (exile_frontier:shards_and_steam/stores_silo), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/bellbronze
advancement grant @s until exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/bellbronze
exile trial skill all 10
give @s exile_frontier:bellbronze_ingot 1
give @s exile_frontier:tuned_core 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Winter Granary"}]
