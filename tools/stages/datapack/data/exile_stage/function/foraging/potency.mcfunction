# An eye for herbs (exile_core:foraging/potency), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:foraging/censer
exile trial skill all 5
exile trial skill foraging 29
give @s hexalia:censer 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"An eye for herbs"}]
