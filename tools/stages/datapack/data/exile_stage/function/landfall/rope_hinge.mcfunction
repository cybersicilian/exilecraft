# A Flexible Joint (exile_core:landfall/rope_hinge), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/pegs
exile trial skill all 1
give @s exile_core:wooden_peg 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Flexible Joint"}]
