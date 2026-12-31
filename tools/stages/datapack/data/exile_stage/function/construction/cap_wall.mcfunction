# Cap the Wall (exile_core:construction/cap_wall), act 0
gamemode survival @s
advancement grant @s until exile_core:construction/dress
exile trial skill all 1
give @s minecraft:stone_slab 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Cap the Wall"}]
