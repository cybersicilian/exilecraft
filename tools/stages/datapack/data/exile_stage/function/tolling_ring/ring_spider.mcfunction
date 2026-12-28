# Clear the Rafters (exile_frontier:tolling_ring/ring_spider), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_guard
advancement grant @s until exile_frontier:tolling_ring/ring_guard
exile trial skill all 5
give @s tconstruct:plate_shield 1
summon minecraft:spider ~4 ~ ~
summon minecraft:cave_spider ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Clear the Rafters"}]
