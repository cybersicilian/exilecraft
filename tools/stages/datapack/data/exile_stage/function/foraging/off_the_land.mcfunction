# Off the land (exile_core:foraging/off_the_land), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:foraging/potency
exile trial skill all 5
exile trial skill foraging 98
give @s hexalia:mandrake 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Off the land"}]
