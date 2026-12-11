# The cure (exile_core:alchemy/cure), act 0
gamemode survival @s
advancement grant @s until exile_core:alchemy/cauldron
exile trial skill all 1
give @s exile_core:draught 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The cure"}]
