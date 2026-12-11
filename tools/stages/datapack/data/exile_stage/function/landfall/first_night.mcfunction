# The First Night (exile_core:landfall/first_night), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/awake
exile trial skill all 1
give @s minecraft:flint 1
time set 12800
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The First Night"}]
