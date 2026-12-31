# exile_core:grow_room: walk in, shut the door, till the dirt at the far end (sunless there) and plant
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/grow_room {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/grow_room {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/grow_room {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/grow_room {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s tconstruct:kama
give @s minecraft:wheat_seeds 8
tellraw @s [{"text": "grow_room: ", "color": "aqua"}, {"text": "walk in, shut the door, till the dirt at the far end (sunless there) and plant", "color": "gray"}]
