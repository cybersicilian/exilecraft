# Fertigation (exile_core:fields/fertigation), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:fields/sprinkler
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s create_things_and_misc:sprinkler 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Fertigation"}]
