# exile_core:listening_shelf: put cobblestone in the chest, then use the shelf holding cobblestone: the chest clicks
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/listening_shelf {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/listening_shelf {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/listening_shelf {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/listening_shelf {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:cobblestone 16
tellraw @s [{"text": "listening_shelf: ", "color": "aqua"}, {"text": "put cobblestone in the chest, then use the shelf holding cobblestone: the chest clicks", "color": "gray"}]
