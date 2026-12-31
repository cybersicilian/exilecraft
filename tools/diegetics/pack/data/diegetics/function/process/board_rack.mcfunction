# exile_core:board_rack: use the side of the stump with an empty hand to stand up its recipe board
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/board_rack {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/board_rack {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/board_rack {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/board_rack {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:oak_planks 8
give @s minecraft:stick 8
give @s minecraft:oak_log 4
tellraw @s [{"text": "board_rack: ", "color": "aqua"}, {"text": "use the side of the stump with an empty hand to stand up its recipe board", "color": "gray"}]
