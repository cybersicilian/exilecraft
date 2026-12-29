# Patched Up (exile_core:landfall/bandage), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/basic_medicine
exile trial skill all 1
give @s exile_core:bandage 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Patched Up"}]
