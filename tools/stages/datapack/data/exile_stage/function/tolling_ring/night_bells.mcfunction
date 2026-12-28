# The Tuning Fork (exile_frontier:tolling_ring/night_bells), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/press
advancement grant @s until exile_frontier:tolling_ring/route_coke
advancement grant @s until exile_frontier:tolling_ring/route_smeltery
advancement grant @s until exile_frontier:tolling_ring/route_cast_iron
advancement grant @s until exile_frontier:tolling_ring/route_bloom
advancement grant @s until exile_frontier:tolling_ring/route_brass
advancement grant @s until exile_frontier:tolling_ring/route_wire
advancement grant @s until exile_frontier:tolling_ring/route_fluids
advancement grant @s until exile_frontier:tolling_ring/route_road
advancement grant @s until exile_frontier:tolling_ring/route_market
advancement grant @s until exile_frontier:tolling_ring/route_draught
advancement grant @s until exile_frontier:tolling_ring/route_delve
exile trial skill all 5
give @s create:mechanical_press 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Tuning Fork"}]
