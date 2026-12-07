# exile_core:fire_control: assemble the mount (a redstone pulse on it), shelve the rounds in the rack, use fire control to read them, the spider 10 blocks off comes for you
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/build/fire_control {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/build/fire_control {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/build/fire_control {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/build/fire_control {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s createbigcannons:ap_autocannon_round 32
give @s minecraft:redstone_torch
tellraw @s [{"text": "fire_control: ", "color": "aqua"}, {"text": "assemble the mount (a redstone pulse on it), shelve the rounds in the rack, use fire control to read them, the spider 10 blocks off comes for you", "color": "gray"}]
tellraw @s [{"text": "not set up: ", "color": "yellow"}, {"text": "the cannon is placed unassembled; pulse the mount by hand (#2564)", "color": "gray"}]
