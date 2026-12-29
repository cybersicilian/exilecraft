# Water Where It’s Needed (exile_frontier:tolling_ring/water), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/press
exile trial skill all 5
give @s create:mechanical_press 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Water Where It\u2019s Needed"}]
