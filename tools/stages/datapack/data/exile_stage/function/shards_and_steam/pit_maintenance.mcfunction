# Under the Siding (exile_frontier:shards_and_steam/pit_maintenance), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/pit_crush
advancement grant @s until exile_frontier:shards_and_steam/pit_crush
exile trial skill all 10
give @s create:crushing_wheel 2
give @s create:crushed_raw_lead 1
give @s create:crushed_raw_gold 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Under the Siding"}]
