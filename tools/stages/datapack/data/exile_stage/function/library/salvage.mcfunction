# The salvage table (exile_core:library/salvage), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s until exile_core:library/library
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 15
give @s exile_core:arcana_bench 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The salvage table"}]
