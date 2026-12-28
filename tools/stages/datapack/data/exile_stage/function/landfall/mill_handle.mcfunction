# By Hand (exile_core:landfall/mill_handle), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/alloy
exile trial skill all 1
give @s create:andesite_alloy 1
give @s create:andesite_casing 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"By Hand"}]
