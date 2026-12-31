# Bind a Book (exile_core:construction/bind_book), act 0
gamemode survival @s
advancement grant @s until exile_core:construction/paper
exile trial skill all 1
give @s minecraft:paper 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Bind a Book"}]
