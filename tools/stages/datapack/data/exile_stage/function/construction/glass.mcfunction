# Stained glass (exile_core:construction/glass), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:construction/masonry
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s chipped:mason_table 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Stained glass"}]
