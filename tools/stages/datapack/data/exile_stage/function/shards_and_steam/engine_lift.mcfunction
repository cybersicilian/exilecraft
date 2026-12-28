# Up to the Gantry (exile_frontier:shards_and_steam/engine_lift), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/engine_drives
advancement grant @s until exile_frontier:shards_and_steam/engine_drives
exile trial skill all 10
give @s create_connected:freewheel_clutch 1
give @s create_connected:centrifugal_clutch 1
give @s create:gearbox 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Up to the Gantry"}]
