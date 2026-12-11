# High voltage (exile_frontier:foundry_keeper/pylons), act 4
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s only exile_frontier:foundry_keeper/root
advancement grant @s until exile_frontier:first_spark/spark
exile trial skill all 22
give @s createaddition:capacitor 1
give @s immersiveengineering:connector_lv 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"High voltage"}]
