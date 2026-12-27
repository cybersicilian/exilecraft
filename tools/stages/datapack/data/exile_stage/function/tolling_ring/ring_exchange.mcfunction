# Show the Prices (exile_frontier:tolling_ring/ring_exchange), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/route_market
advancement grant @s until exile_frontier:tolling_ring/route_market
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Show the Prices"}]
