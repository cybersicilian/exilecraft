# exile_frontier:noon_reader: Run in Long Noon. Stand within five blocks of the end rod, then crouch and use amethyst on it with your other hand empty.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/noon_reader
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/noon_reader
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/noon_reader
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/noon_reader
give @s minecraft:amethyst_shard
tellraw @s [{"text": "noon_reader: ", "color": "aqua"}, {"text": "Run in Long Noon. Stand within five blocks of the end rod, then crouch and use amethyst on it with your other hand empty.", "color": "gray"}]
