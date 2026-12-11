# Furnished (exile_core:construction/furnished), act 0
gamemode survival @s
advancement grant @s until exile_core:construction/carpentry
exile trial skill all 1
give @s chipped:carpenters_table 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Furnished"}]
