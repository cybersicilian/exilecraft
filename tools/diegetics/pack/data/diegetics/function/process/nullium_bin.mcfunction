# exile_core:nullium_bin: Feed the bin a block of dirt. Anything you put in it is lost.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/nullium_bin
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/nullium_bin
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/nullium_bin
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/nullium_bin
give @s minecraft:dirt 4
tellraw @s [{"text": "nullium_bin: ", "color": "aqua"}, {"text": "Feed the bin a block of dirt. Anything you put in it is lost.", "color": "gray"}]
