# A bank terminal (exile_commons:commons/bank), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s until exile_commons:commons/shop
advancement grant @s until exile_frontier:shards_and_steam/root
exile trial skill all 10
give @s numismatics:salepoint 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A bank terminal"}]
