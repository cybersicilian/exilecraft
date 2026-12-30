# exile_core:dump_bed: Load dirt into the bed, check it empty-handed, then sneak and use it to tip the load.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/dump_bed
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/dump_bed
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/dump_bed
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/dump_bed
give @s minecraft:dirt 8
tellraw @s [{"text": "dump_bed: ", "color": "aqua"}, {"text": "Load dirt into the bed, check it empty-handed, then sneak and use it to tip the load.", "color": "gray"}]
