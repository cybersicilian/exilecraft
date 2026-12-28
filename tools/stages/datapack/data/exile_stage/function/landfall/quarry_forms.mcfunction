# Two Casting Patterns (exile_core:landfall/quarry_forms), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/copper
exile trial skill all 1
give @s exile_core:crucible 1
give @s minecraft:copper_ingot 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Two Casting Patterns"}]
