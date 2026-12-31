# exile_core:workpiece: lay both ingots, tap with granite to chalk the pick, sneak-use with an empty main hand and tongs offhand to lift, hold use over the fire until it flares, lay it back and hit the crosses
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/workpiece
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/workpiece
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/workpiece
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/workpiece
give @s minecraft:iron_ingot 2
give @s exile_tinkers:loose_granite
give @s exile_tinkers:tongs
give @s minecraft:stick 8
tellraw @s [{"text": "workpiece: ", "color": "aqua"}, {"text": "lay both ingots, tap with granite to chalk the pick, sneak-use with an empty main hand and tongs offhand to lift, hold use over the fire until it flares, lay it back and hit the crosses", "color": "gray"}]
