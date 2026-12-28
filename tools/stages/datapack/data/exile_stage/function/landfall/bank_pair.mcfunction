# The Angler’s Return (exile_core:landfall/bank_pair), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/bank_fry
advancement grant @s until exile_core:landfall/bank_box
exile trial skill all 1
give @s farmersdelight:cutting_board 1
give @s exile_core:box_trap 1
give @s exile_core:netted_critter 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Angler\u2019s Return"}]
