# exile_genomics:seed_library: Store a seed, then sneak and use the library empty-handed to store the rest. Use the board to withdraw a packet.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/seed_library
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/seed_library
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/seed_library
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/seed_library
give @s minecraft:wheat_seeds 8
tellraw @s [{"text": "seed_library: ", "color": "aqua"}, {"text": "Store a seed, then sneak and use the library empty-handed to store the rest. Use the board to withdraw a packet.", "color": "gray"}]
