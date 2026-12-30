# exile_wilderness:discovery_pen_float: Use this kit by the sea. Empty both cod buckets into the pen, then offer dried kelp at the float.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_pen_float
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_pen_float
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_pen_float
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_pen_float
give @s minecraft:cod_bucket 2
give @s minecraft:dried_kelp 4
tellraw @s [{"text": "discovery_pen_float: ", "color": "aqua"}, {"text": "Use this kit by the sea. Empty both cod buckets into the pen, then offer dried kelp at the float.", "color": "gray"}]
