# The Dissonance (exile_frontier:shards_and_steam/dissonance), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
exile trial skill all 10
locate biome exile_frontier:dissonance
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Dissonance"}]
