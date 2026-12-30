# exile_core:discovery_olla: Fill the buried olla with water. Check it empty-handed as the soil darkens.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_olla
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_olla
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_olla
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_olla
give @s minecraft:water_bucket
tellraw @s [{"text": "discovery_olla: ", "color": "aqua"}, {"text": "Fill the buried olla with water. Check it empty-handed as the soil darkens.", "color": "gray"}]
