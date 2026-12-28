# Salt Works (exile_frontier:tolling_ring/ring_brine), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_decant
advancement grant @s until exile_frontier:tolling_ring/ring_decant
exile trial skill all 5
give @s create:item_drain 1
give @s minecraft:water_bucket 1
give @s create:andesite_funnel 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Salt Works"}]
