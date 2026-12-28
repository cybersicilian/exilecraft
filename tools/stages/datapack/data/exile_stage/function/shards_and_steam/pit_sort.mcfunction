# A Chute for Each Ore (exile_frontier:shards_and_steam/pit_sort), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/pit_loading
advancement grant @s until exile_frontier:shards_and_steam/pit_loading
exile trial skill all 10
give @s create:cart_assembler 1
give @s create:portable_storage_interface 2
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Chute for Each Ore"}]
