# exile_core:process_coppice: use the grown stool bare-handed to cut withies, then a bowl on the weeping rubber log to draw latex
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_coppice
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_coppice
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_coppice
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_coppice
give @s minecraft:bowl 4
tellraw @s [{"text": "process_coppice: ", "color": "aqua"}, {"text": "use the grown stool bare-handed to cut withies, then a bowl on the weeping rubber log to draw latex", "color": "gray"}]
