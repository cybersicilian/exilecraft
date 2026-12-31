# exile_core:rtg: Insert a pellet, check the output and remove the pellet empty-handed.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/rtg
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/rtg
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/rtg
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/rtg
give @s hbm:rtg_pellet
tellraw @s [{"text": "rtg: ", "color": "aqua"}, {"text": "Insert a pellet, check the output and remove the pellet empty-handed.", "color": "gray"}]
