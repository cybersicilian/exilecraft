# Hot Brass (exile_frontier:tolling_ring/brass), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/press
advancement grant @s until exile_frontier:tolling_ring/route_zinc
exile trial skill all 5
give @s create:mechanical_press 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Hot Brass"}]
