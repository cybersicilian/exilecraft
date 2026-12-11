# The censer (exile_core:foraging/censer), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:foraging/herbs
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s hexalia:mandrake 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The censer"}]
