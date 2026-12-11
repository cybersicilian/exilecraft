# The specimen tray (exile_core:gemcutting/tray), act 0
gamemode survival @s
advancement grant @s until exile_core:gemcutting/geode
exile trial skill all 1
give @s exile_core:geode_nodule 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The specimen tray"}]
