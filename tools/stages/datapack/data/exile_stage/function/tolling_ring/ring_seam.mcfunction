# Read the Seam (exile_frontier:tolling_ring/ring_seam), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_safe_exit
advancement grant @s until exile_frontier:tolling_ring/ring_safe_exit
exile trial skill all 5
give @s minecraft:ladder 6
give @s minecraft:stone_bricks 1
give @s minecraft:lantern 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Read the Seam"}]
