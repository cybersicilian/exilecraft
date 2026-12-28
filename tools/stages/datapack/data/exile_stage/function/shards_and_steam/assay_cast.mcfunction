# Three Matched Gears (exile_frontier:shards_and_steam/assay_cast), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/assay_lab
advancement grant @s until exile_frontier:shards_and_steam/assay_lab
exile trial skill all 10
exile trial skill engineering 9
give @s exile_core:alchemy_bench 1
give @s exile_core:retort 1
give @s exile_core:silver_wire 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Three Matched Gears"}]
