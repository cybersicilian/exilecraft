# A shop (exile_commons:commons/shop), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s until exile_commons:commons/town
advancement grant @s until exile_frontier:shards_and_steam/root
exile trial skill all 10
give @s exile_commons:garnet_bead 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A shop"}]
