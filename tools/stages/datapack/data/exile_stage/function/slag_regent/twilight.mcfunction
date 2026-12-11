# Endless dusk (exile_frontier:slag_regent/twilight), act 5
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
advancement grant @s only exile_frontier:slag_regent/root
advancement grant @s until exile_frontier:slag_regent/scorchsteel
exile trial skill all 30
give @s exile_frontier:keepers_crucible 1
give @s exile_frontier:scorchsteel_ingot 1
execute in twilightforest:twilight_forest run tp @s ~ 200 ~
effect give @s minecraft:slow_falling 60
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Endless dusk"}]
