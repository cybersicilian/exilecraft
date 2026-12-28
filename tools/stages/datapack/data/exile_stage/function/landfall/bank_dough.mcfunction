# Down to the River (exile_core:landfall/bank_dough), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/twist
exile trial skill all 1
locate biome minecraft:river|minecraft:frozen_river
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Down to the River"}]
