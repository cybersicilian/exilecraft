# exile_core:feeding_trough: stock the trough with wheat; once the cow has eaten, milk it
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/feeding_trough
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/feeding_trough
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/feeding_trough
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/feeding_trough
give @s minecraft:wheat 16
give @s minecraft:bucket
tellraw @s [{"text": "feeding_trough: ", "color": "aqua"}, {"text": "stock the trough with wheat; once the cow has eaten, milk it", "color": "gray"}]
