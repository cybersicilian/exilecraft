# Stand at the start of act 3: First Spark
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
exile trial skill all 15
tellraw @s [{"text":"Staged: the start of act 3, First Spark","color":"gold"}]
