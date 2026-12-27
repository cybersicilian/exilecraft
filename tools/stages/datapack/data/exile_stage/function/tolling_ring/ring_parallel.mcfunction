# Side by Side (exile_frontier:tolling_ring/ring_parallel), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_reverse
advancement grant @s until exile_frontier:tolling_ring/ring_reverse
exile trial skill all 5
give @s create:gearshift 1
give @s minecraft:redstone_torch 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Side by Side"}]
