# A trophy's worth (exile_core:hunting/trophy), act 0
gamemode survival @s
advancement grant @s until exile_core:hunting/pelt
exile trial skill all 1
give @s exile_core:pelt 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A trophy's worth"}]
