# exile_core:discovery_specimens: Craft a Sketching Kit from the feather, stick and paper. Use it on the stone twice.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_specimens
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_specimens
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_specimens
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_specimens
give @s minecraft:feather
give @s minecraft:stick
give @s minecraft:paper
tellraw @s [{"text": "discovery_specimens: ", "color": "aqua"}, {"text": "Craft a Sketching Kit from the feather, stick and paper. Use it on the stone twice.", "color": "gray"}]
