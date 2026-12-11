# Superheated Press (exile_frontier:foundry_keeper/superheat_press), act 4
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s only exile_frontier:foundry_keeper/root
advancement grant @s until exile_frontier:tolling_ring/press_goods
exile trial skill all 22
give @s minecraft:hay_block 1
give @s minecraft:redstone_block 1
give @s minecraft:iron_block 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Superheated Press"}]
