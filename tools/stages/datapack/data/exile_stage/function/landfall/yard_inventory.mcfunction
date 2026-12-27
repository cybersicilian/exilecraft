# A Wall of Bins (exile_core:landfall/yard_inventory), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/yard_crank
exile trial skill all 1
give @s exile_core:crank_sawmill 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Wall of Bins"}]
