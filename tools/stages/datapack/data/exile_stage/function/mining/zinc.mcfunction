# Zinc (exile_core:mining/zinc), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:mining/iron
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s minecraft:raw_iron 8
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Zinc"}]
