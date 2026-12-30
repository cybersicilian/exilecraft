# exile_legends:census_board: use the board bare-handed to pin up the town's faces; point at one to read its line
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/census_board
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/census_board
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/census_board
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/census_board
commons found Demo Town
exile demo_state townsfolk
tellraw @s [{"text": "census_board: ", "color": "aqua"}, {"text": "use the board bare-handed to pin up the town's faces; point at one to read its line", "color": "gray"}]
