# exile_frontier:cannon_frame: Inspect the frame here. Take the frame and lens to the Stellar Cannon to test the chargers.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/cannon_frame
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/cannon_frame
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/cannon_frame
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/cannon_frame
give @s exile_frontier:cannon_frame
give @s exile_frontier:starlit_lens
tellraw @s [{"text": "cannon_frame: ", "color": "aqua"}, {"text": "Inspect the frame here. Take the frame and lens to the Stellar Cannon to test the chargers.", "color": "gray"}]
