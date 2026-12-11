# The Davy lamp (exile_core:mining/davy), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:mining/coal
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s minecraft:coal 16
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Davy lamp"}]
