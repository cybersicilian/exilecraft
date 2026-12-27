# The Reeve’s Supplier (exile_frontier:tolling_ring/ring_supplier), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_roadside
advancement grant @s until exile_frontier:tolling_ring/ring_roadside
exile trial skill all 5
give @s exile_commons:trade_post 1
give @s minecraft:chain 2
give @s minecraft:lantern 2
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Reeve\u2019s Supplier"}]
