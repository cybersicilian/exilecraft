# The Loading Bay (exile_core:landfall/mill_loading), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/depot
exile trial skill all 1
give @s create:depot 1
give @s create:andesite_funnel 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Loading Bay"}]
