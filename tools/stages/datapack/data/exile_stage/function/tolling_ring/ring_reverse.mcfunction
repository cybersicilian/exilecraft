# Reverse Gear (exile_frontier:tolling_ring/ring_reverse), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_cutoff
advancement grant @s until exile_frontier:tolling_ring/ring_cutoff
exile trial skill all 5
give @s create:clutch 1
give @s minecraft:lever 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Reverse Gear"}]
