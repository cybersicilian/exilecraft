# exile_core:reactor: Line up the stabilisers with the core and injector. Check the core before charging it.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/reactor
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/reactor
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/reactor
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/reactor
give @s draconicevolution:reactor_stabilizer 4
give @s draconicevolution:reactor_injector
tellraw @s [{"text": "reactor: ", "color": "aqua"}, {"text": "Line up the stabilisers with the core and injector. Check the core before charging it.", "color": "gray"}]
