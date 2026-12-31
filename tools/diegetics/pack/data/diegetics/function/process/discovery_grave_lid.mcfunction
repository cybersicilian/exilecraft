# exile_frontier:discovery_grave_lid: Close the lid empty-handed. Toss a stick onto it from across the court.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_grave_lid
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_grave_lid
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_grave_lid
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_grave_lid
give @s minecraft:stick
tellraw @s [{"text": "discovery_grave_lid: ", "color": "aqua"}, {"text": "Close the lid empty-handed. Toss a stick onto it from across the court.", "color": "gray"}]
