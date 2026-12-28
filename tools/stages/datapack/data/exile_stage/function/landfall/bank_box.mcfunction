# A Live Catch (exile_core:landfall/bank_box), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/bank_pot
exile trial skill all 1
give @s exile_core:cut_bait 1
give @s exile_core:fish_pot 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Live Catch"}]
