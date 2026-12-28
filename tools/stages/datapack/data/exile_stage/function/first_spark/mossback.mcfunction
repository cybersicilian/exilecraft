# The Mossback Engine (exile_frontier:first_spark/mossback), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/route_core
advancement grant @s until exile_frontier:first_spark/route_spark
advancement grant @s until exile_frontier:first_spark/route_wires
advancement grant @s until exile_frontier:first_spark/route_bronze
advancement grant @s until exile_frontier:first_spark/route_facade
advancement grant @s until exile_frontier:first_spark/route_computer
advancement grant @s until exile_frontier:first_spark/route_drawers
advancement grant @s until exile_frontier:first_spark/route_controller
advancement grant @s until exile_frontier:first_spark/route_magnet
advancement grant @s until exile_frontier:first_spark/route_overhead
advancement grant @s until exile_frontier:first_spark/route_wheels
advancement grant @s until exile_frontier:first_spark/route_kitchen
advancement grant @s until exile_frontier:first_spark/route_novice
advancement grant @s until exile_frontier:first_spark/route_vault
advancement grant @s until exile_frontier:first_spark/route_monument
exile trial skill all 15
exile boss mossback_engine trial
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Mossback Engine"}]
