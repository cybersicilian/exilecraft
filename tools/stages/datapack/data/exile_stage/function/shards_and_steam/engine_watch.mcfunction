# Shift Change (exile_frontier:shards_and_steam/engine_watch), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/engine_lift
advancement grant @s until exile_frontier:shards_and_steam/engine_lift
exile trial skill all 10
exile trial skill engineering 14
give @s create:rope_pulley 1
give @s create:gearshift 1
give @s create:contraption_controls 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Shift Change"}]
