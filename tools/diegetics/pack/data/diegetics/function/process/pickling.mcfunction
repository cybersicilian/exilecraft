# exile_core:pickling: use vinegar on the empty crock for brine, then put onions or eggs in
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/pickling
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/pickling
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/pickling
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/pickling
give @s culturaldelights:vinegar 2
give @s farmersdelight:onion 4
give @s minecraft:egg 4
tellraw @s [{"text": "pickling: ", "color": "aqua"}, {"text": "use vinegar on the empty crock for brine, then put onions or eggs in", "color": "gray"}]
