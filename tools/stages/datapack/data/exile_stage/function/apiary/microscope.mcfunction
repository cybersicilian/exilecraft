# The microscope (exile_core:apiary/microscope), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s until exile_core:apiary/frame
advancement grant @s until exile_frontier:shards_and_steam/root
exile trial skill all 10
give @s complicated_bees:frame 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The microscope"}]
