# exile_core:bound_chest: put the iron in the bound chest: raiding thieves skip it and take from the plain chest beside it
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/bound_chest {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/bound_chest {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/bound_chest {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/bound_chest {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:iron_ingot 16
give @s minecraft:cobblestone 32
tellraw @s [{"text": "bound_chest: ", "color": "aqua"}, {"text": "put the iron in the bound chest: raiding thieves skip it and take from the plain chest beside it", "color": "gray"}]
