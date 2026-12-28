# A Hub for the Sails (exile_core:landfall/mill_bearing), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/mill_sails
exile trial skill all 1
give @s create:white_sail 8
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Hub for the Sails"}]
