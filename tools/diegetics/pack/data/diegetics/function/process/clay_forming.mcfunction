# exile_core:clay_forming: sneak-use clay on the stone; use bare-handed to pick the shape, clay to add, hit to pinch
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/clay_forming
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/clay_forming
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/clay_forming
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/clay_forming
give @s minecraft:clay_ball 16
tellraw @s [{"text": "clay_forming: ", "color": "aqua"}, {"text": "sneak-use clay on the stone; use bare-handed to pick the shape, clay to add, hit to pinch", "color": "gray"}]
