# An Engine in Reserve (exile_frontier:shards_and_steam/engine_drives), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/engine_isolation
advancement grant @s until exile_frontier:shards_and_steam/engine_isolation
exile trial skill all 10
give @s create:clutch 1
give @s create_connected:overstress_clutch 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"An Engine in Reserve"}]
