# A Watch on the Road (exile_frontier:tolling_ring/ring_patrol), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_spider
advancement grant @s until exile_frontier:tolling_ring/ring_spider
exile trial skill all 5
give @s minecraft:string 3
summon minecraft:pillager ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Watch on the Road"}]
