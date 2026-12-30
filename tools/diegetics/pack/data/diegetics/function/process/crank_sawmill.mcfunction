# exile_core:crank_sawmill: load logs, turn the crank bare-handed (four turns a log), take planks from the front tray
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/crank_sawmill {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/crank_sawmill {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/crank_sawmill {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/crank_sawmill {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:oak_log 4
tellraw @s [{"text": "crank_sawmill: ", "color": "aqua"}, {"text": "load logs, turn the crank bare-handed (four turns a log), take planks from the front tray", "color": "gray"}]
