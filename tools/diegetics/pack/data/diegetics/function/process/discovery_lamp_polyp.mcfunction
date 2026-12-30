# exile_wilderness:discovery_lamp_polyp: Feed the polyp kelp until it matures. Pick it empty-handed.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_lamp_polyp
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_lamp_polyp
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_lamp_polyp
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_lamp_polyp
give @s minecraft:kelp 4
tellraw @s [{"text": "discovery_lamp_polyp: ", "color": "aqua"}, {"text": "Feed the polyp kelp until it matures. Pick it empty-handed.", "color": "gray"}]
