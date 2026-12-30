# exile_core:curing_chamber: The Drying Beam sits at roof centre. Strike the wall with flint. Salt beef at the stump on the left and hang it from a chain. Keep the room cool.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/curing_chamber {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/curing_chamber {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/curing_chamber {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/curing_chamber {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:flint
give @s minecraft:beef 4
give @s exile_core:rock_salt 4
tellraw @s [{"text": "curing_chamber: ", "color": "aqua"}, {"text": "The Drying Beam sits at roof centre. Strike the wall with flint. Salt beef at the stump on the left and hang it from a chain. Keep the room cool.", "color": "gray"}]
