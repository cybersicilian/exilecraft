# The Travelling Joiner (exile_core:landfall/yard_spares), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/yard_bench
exile trial skill all 1
give @s exile_core:workbench 1
give @s tconstruct:part_chest 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Travelling Joiner"}]
