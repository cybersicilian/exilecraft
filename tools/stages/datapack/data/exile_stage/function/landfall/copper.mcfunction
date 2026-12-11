# Copper (exile_core:landfall/copper), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/charcoal
advancement grant @s until exile_core:landfall/clay
exile trial skill all 1
give @s exile_core:charcoal_pit 1
give @s minecraft:charcoal 1
give @s minecraft:clay_ball 4
give @s exile_core:pit_kiln 1
give @s exile_core:crock 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Copper"}]
