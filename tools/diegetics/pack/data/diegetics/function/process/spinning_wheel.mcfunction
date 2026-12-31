# exile_core:spinning_wheel: Put wool on the distaff. Press the treadle four times and finish empty-handed.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/spinning_wheel
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/spinning_wheel
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/spinning_wheel
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/spinning_wheel
give @s minecraft:white_wool 4
tellraw @s [{"text": "spinning_wheel: ", "color": "aqua"}, {"text": "Put wool on the distaff. Press the treadle four times and finish empty-handed.", "color": "gray"}]
