# exile_frontier:mossback_plinth: Fit the two cogwheels, shaft and bronze ingot. Hold Use with the hand crank.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/mossback_plinth
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/mossback_plinth
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/mossback_plinth
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/mossback_plinth
give @s create:cogwheel 2
give @s create:shaft
give @s alloyed:bronze_ingot
give @s create:hand_crank
tellraw @s [{"text": "mossback_plinth: ", "color": "aqua"}, {"text": "Fit the two cogwheels, shaft and bronze ingot. Hold Use with the hand crank.", "color": "gray"}]
