# exile_core:first_hearth: Check the stove for dust, then stack three bricks directly behind it to finish the chimney.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_hearth {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_hearth {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_hearth {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_hearth {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:bricks 3
tellraw @s [{"text": "first_hearth: ", "color": "aqua"}, {"text": "Check the stove for dust, then stack three bricks directly behind it to finish the chimney.", "color": "gray"}]
