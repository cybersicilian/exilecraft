# Freight by Rail (exile_core:engineering/freight), act 0
gamemode survival @s
advancement grant @s until exile_core:engineering/cart
exile trial skill all 1
give @s minecraft:minecart 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Freight by Rail"}]
