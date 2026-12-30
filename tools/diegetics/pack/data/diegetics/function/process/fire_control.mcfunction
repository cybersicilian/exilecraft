# exile_core:fire_control: the cinnabar block behind the mount holds the cannon assembled; shelve the rounds in the rack, use fire control to read them, the spider 10 blocks off comes for you
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/fire_control {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/fire_control {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/fire_control {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/fire_control {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s createbigcannons:ap_autocannon_round 32
tellraw @s [{"text": "fire_control: ", "color": "aqua"}, {"text": "the cinnabar block behind the mount holds the cannon assembled; shelve the rounds in the rack, use fire control to read them, the spider 10 blocks off comes for you", "color": "gray"}]
