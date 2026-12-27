# The Loading Bay (exile_core:landfall/mill_loading), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/mill_loaf
exile trial skill all 1
give @s create:dough 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Loading Bay"}]
