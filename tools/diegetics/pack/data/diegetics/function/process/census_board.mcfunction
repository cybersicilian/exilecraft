# exile_legends:census_board: use the board bare-handed to list the town's people
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/build/census_board
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/build/census_board
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/build/census_board
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/build/census_board
commons found Demo Town
tellraw @s [{"text": "census_board: ", "color": "aqua"}, {"text": "use the board bare-handed to list the town's people", "color": "gray"}]
tellraw @s [{"text": "not set up: ", "color": "yellow"}, {"text": "a fresh town has nobody to list (#2564)", "color": "gray"}]
