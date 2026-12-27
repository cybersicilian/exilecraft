# Follow the Tributary (exile_frontier:shards_and_steam/angler_tributary), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/angler_clock
advancement grant @s until exile_frontier:shards_and_steam/angler_clock
exile trial skill all 10
give @s tide:pocket_watch 1
give @s tide:depth_meter 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Follow the Tributary"}]
