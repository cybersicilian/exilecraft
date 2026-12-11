# A servant (exile_core:dark_arts/servant), act 5
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
exile flag set boss/foundry_keeper
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s from exile_frontier:foundry_keeper/root
advancement grant @s until exile_core:dark_arts/dark_altar
exile trial skill all 30
exile trial skill summoning 34
give @s goety:dark_altar 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A servant"}]
