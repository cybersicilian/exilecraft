# Accounts in Order (exile_frontier:tolling_ring/ring_merchant), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_exchange
advancement grant @s until exile_frontier:tolling_ring/ring_exchange
exile trial skill all 5
give @s exile_commons:market_board 1
give @s exile_commons:market_stall 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Accounts in Order"}]
