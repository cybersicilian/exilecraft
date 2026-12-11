# Blooms that wait (exile_core:foraging/blooms), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:foraging/sunwort
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s exile_core:sunwort_bloom 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Blooms that wait"}]
