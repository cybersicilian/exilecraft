# exile_core:bench: lay a recipe on the top's cells, use the side under the top to craft; bare-handed with nothing laid stands the recipe cards
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/bench {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/bench {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/bench {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/bench {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:oak_planks 8
give @s minecraft:stick 4
tellraw @s [{"text": "bench: ", "color": "aqua"}, {"text": "lay a recipe on the top's cells, use the side under the top to craft; bare-handed with nothing laid stands the recipe cards", "color": "gray"}]
