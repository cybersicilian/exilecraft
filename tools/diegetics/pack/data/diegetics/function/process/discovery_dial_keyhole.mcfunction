# exile_frontier:discovery_dial_keyhole: Hold Use on the keyhole. Release before the last click to keep the key.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_dial_keyhole
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_dial_keyhole
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_dial_keyhole
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_dial_keyhole
give @s exile_frontier:winding_key
tellraw @s [{"text": "discovery_dial_keyhole: ", "color": "aqua"}, {"text": "Hold Use on the keyhole. Release before the last click to keep the key.", "color": "gray"}]
