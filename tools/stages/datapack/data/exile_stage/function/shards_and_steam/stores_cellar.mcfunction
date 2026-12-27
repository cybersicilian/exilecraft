# Down in the Cellar (exile_frontier:shards_and_steam/stores_cellar), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/stores_silo
advancement grant @s until exile_frontier:shards_and_steam/stores_silo
exile trial skill all 10
give @s minecraft:wheat 12
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Down in the Cellar"}]
