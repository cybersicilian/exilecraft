# exile_frontier:discovery_hangar_lock: Use the key on the hangar lock. Opening the door spends the key.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_hangar_lock
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_hangar_lock
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_hangar_lock
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_hangar_lock
give @s exile_frontier:hangar_key
tellraw @s [{"text": "discovery_hangar_lock: ", "color": "aqua"}, {"text": "Use the key on the hangar lock. Opening the door spends the key.", "color": "gray"}]
