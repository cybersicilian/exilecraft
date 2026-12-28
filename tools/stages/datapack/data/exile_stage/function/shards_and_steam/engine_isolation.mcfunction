# Two Ways to Stop (exile_frontier:shards_and_steam/engine_isolation), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/engine_dials
advancement grant @s until exile_frontier:shards_and_steam/engine_dials
exile trial skill all 10
give @s create:speedometer 1
give @s create:stressometer 1
give @s create:goggles 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Two Ways to Stop"}]
