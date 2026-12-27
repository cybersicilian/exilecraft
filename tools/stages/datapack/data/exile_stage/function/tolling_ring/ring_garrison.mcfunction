# All Roads Home (exile_frontier:tolling_ring/ring_garrison), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_patrol
advancement grant @s until exile_frontier:tolling_ring/ring_patrol
exile trial skill all 5
give @s tconstruct:longbow 1
summon minecraft:drowned ~4 ~ ~
summon minecraft:creeper ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"All Roads Home"}]
