# Salt and Hooks (exile_core:landfall/pantry_salt), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/pantry_pots
exile trial skill all 1
give @s exile_core:unfired_cooking_pot 1
give @s exile_core:clay_cooking_pot 1
give @s exile_core:ladle 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Salt and Hooks"}]
