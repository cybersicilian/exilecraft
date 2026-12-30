# exile_wilderness:discovery_atlas: Craft the Atlas with the book and empty map. Walk a short distance, open it and press Space to centre it.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_atlas
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_atlas
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_atlas
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_atlas
give @s minecraft:book
give @s minecraft:map
tellraw @s [{"text": "discovery_atlas: ", "color": "aqua"}, {"text": "Craft the Atlas with the book and empty map. Walk a short distance, open it and press Space to centre it.", "color": "gray"}]
