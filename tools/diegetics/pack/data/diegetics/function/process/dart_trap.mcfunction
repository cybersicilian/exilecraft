# exile_wilderness:dart_trap: Flip the lever to fire an arrow away from you. Disarm the trap with the wrench and test it again.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/dart_trap {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/dart_trap {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/dart_trap {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/dart_trap {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s create:wrench
tellraw @s [{"text": "dart_trap: ", "color": "aqua"}, {"text": "Flip the lever to fire an arrow away from you. Disarm the trap with the wrench and test it again.", "color": "gray"}]
