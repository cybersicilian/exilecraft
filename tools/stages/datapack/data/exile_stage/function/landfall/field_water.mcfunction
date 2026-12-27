# Water from the Air (exile_core:landfall/field_water), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/field_rows
exile trial skill all 1
give @s minecraft:wheat 1
give @s minecraft:carrots 1
give @s minecraft:potatoes 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Water from the Air"}]
