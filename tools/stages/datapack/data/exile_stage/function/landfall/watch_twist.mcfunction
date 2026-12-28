# Spider Silk (exile_core:landfall/watch_twist), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/first_night
exile trial skill all 1
summon minecraft:spider ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Spider Silk"}]
