# Keep Your Distance (exile_core:landfall/watch_lance), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/watch_racks
exile trial skill all 1
give @s exile_core:weapon_rack 1
give @s exile_core:armour_rack 1
summon minecraft:creeper ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Keep Your Distance"}]
