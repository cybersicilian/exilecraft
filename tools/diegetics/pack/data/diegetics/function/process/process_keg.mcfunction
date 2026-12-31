# exile_core:process_keg: pour water in, then wheat, seeds and a brown mushroom one by one (beer, Cooking 5), close it and wait, pour with a tankard
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_keg
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_keg
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_keg
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_keg
give @s minecraft:water_bucket
give @s minecraft:wheat 4
give @s minecraft:wheat_seeds 4
give @s minecraft:brown_mushroom 2
give @s brewinandchewin:tankard 4
tellraw @s [{"text": "process_keg: ", "color": "aqua"}, {"text": "pour water in, then wheat, seeds and a brown mushroom one by one (beer, Cooking 5), close it and wait, pour with a tankard", "color": "gray"}]
