# Still Water (exile_core:landfall/bank_pot), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/bank_line
exile trial skill all 1
give @s tconstruct:fishing_rod 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Still Water"}]
