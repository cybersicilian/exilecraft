# Vein sense (exile_core:mining/veins), act 0
gamemode survival @s
advancement grant @s until exile_core:mining/copper
exile trial skill all 1
exile trial skill mining 19
give @s minecraft:raw_copper 8
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Vein sense"}]
