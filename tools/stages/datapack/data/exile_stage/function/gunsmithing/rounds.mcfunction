# Powder and ball (exile_core:gunsmithing/rounds), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:gunsmithing/flintlock
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s irons_artifice:flintlock 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Powder and ball"}]
