# Pithead Loading Bay (exile_frontier:tolling_ring/ring_pithead), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_seam
advancement grant @s until exile_frontier:tolling_ring/ring_seam
exile trial skill all 5
give @s create:raw_zinc 1
give @s minecraft:raw_iron 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Pithead Loading Bay"}]
