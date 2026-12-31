# exile_core:drawing_bench: load ingots (or sheets), turn the crank bare-handed (three turns a piece), take plates (or wire) from the front tray
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/drawing_bench {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/drawing_bench {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/drawing_bench {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/drawing_bench {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:iron_ingot 4
give @s create:iron_sheet 2
tellraw @s [{"text": "drawing_bench: ", "color": "aqua"}, {"text": "load ingots (or sheets), turn the crank bare-handed (three turns a piece), take plates (or wire) from the front tray", "color": "gray"}]
