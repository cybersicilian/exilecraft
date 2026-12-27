# Ready at the Door (exile_core:landfall/watch_racks), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/watch_door
exile trial skill all 1
give @s minecraft:oak_door 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Ready at the Door"}]
