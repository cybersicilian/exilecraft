# Return the Straw (exile_core:fields/compost), act 0
gamemode survival @s
advancement grant @s until exile_core:fields/sow
exile trial skill all 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Return the Straw"}]
