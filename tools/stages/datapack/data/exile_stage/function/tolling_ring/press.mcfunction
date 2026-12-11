# Mechanical Press (exile_frontier:tolling_ring/press), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_core:landfall/turning
exile trial skill all 5
give @s create:andesite_alloy 1
give @s create:water_wheel 1
give @s create:millstone 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Mechanical Press"}]
