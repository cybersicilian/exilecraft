# The Soup Counter (exile_frontier:tolling_ring/ring_soup), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_kitchen_garden
advancement grant @s until exile_frontier:tolling_ring/ring_kitchen_garden
exile trial skill all 5
give @s farmersdelight:organic_compost 1
give @s farmersdelight:onion 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Soup Counter"}]
