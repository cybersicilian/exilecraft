# Gem cutting (exile_core:library/gem_cutter), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s until exile_core:library/salvage
advancement grant @s until exile_frontier:shards_and_steam/root
exile trial skill all 15
give @s apotheosis:salvaging_table 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Gem cutting"}]
