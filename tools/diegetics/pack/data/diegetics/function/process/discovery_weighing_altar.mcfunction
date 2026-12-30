# exile_frontier:discovery_weighing_altar: Place the heart on the altar in the hall. Check the pan when the hall empties.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_weighing_altar
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_weighing_altar
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_weighing_altar
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_weighing_altar
give @s exile_frontier:canopic_heart
tellraw @s [{"text": "discovery_weighing_altar: ", "color": "aqua"}, {"text": "Place the heart on the altar in the hall. Check the pan when the hall empties.", "color": "gray"}]
