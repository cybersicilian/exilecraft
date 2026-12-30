# exile_core:discovery_drip_line: Fill the line with water, then add bone meal. Check the water level empty-handed.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_drip_line
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_drip_line
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_drip_line
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_drip_line
give @s minecraft:water_bucket
give @s minecraft:bone_meal 4
tellraw @s [{"text": "discovery_drip_line: ", "color": "aqua"}, {"text": "Fill the line with water, then add bone meal. Check the water level empty-handed.", "color": "gray"}]
