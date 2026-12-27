# From Field to Store (exile_frontier:first_spark/field_service), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/mobile_store
advancement grant @s until exile_frontier:first_spark/mobile_store
advancement grant @s until exile_frontier:first_spark/receiving_dock
exile trial skill all 15
give @s create:portable_storage_interface 2
give @s create:brass_tunnel 1
give @s storagedrawers:controller_io 1
give @s create:smart_chute 1
give @s create:brass_funnel 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"From Field to Store"}]
