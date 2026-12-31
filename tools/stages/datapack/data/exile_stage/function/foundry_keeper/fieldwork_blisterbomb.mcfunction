# A Cloud of Blight (exile_frontier:foundry_keeper/fieldwork_blisterbomb), act 4
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s only exile_frontier:foundry_keeper/root
advancement grant @s until exile_frontier:foundry_keeper/fieldwork_berries
exile trial skill all 22
give @s undergarden:rotten_blisterberry 6
give @s undergarden:twistytwig 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Cloud of Blight"}]
