# The Undergarden (exile_frontier:foundry_keeper/undergarden), act 4
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s only exile_frontier:foundry_keeper/root
advancement grant @s until exile_frontier:foundry_keeper/keeper
exile trial skill all 22
execute in undergarden:undergarden run tp @s ~ 200 ~
effect give @s minecraft:slow_falling 60
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Undergarden"}]
