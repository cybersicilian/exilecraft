# exile_core:process_factory: use the controller to form the factory; put cobblestone in the chest outside the right wall (the hopper feeds the port); wrench the port to change its role
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/process_factory {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/process_factory {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/process_factory {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/process_factory {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s create:wrench
give @s minecraft:cobblestone 32
tellraw @s [{"text": "process_factory: ", "color": "aqua"}, {"text": "use the controller to form the factory; put cobblestone in the chest outside the right wall (the hopper feeds the port); wrench the port to change its role", "color": "gray"}]
