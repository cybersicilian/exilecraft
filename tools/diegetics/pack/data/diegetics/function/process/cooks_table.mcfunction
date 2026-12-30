# exile_core:cooks_table: use the cook's table to stand up its cards, then pick cooked beef or a baked potato
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/cooks_table {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/cooks_table {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/cooks_table {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/cooks_table {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:beef 4
give @s minecraft:potato 4
tellraw @s [{"text": "cooks_table: ", "color": "aqua"}, {"text": "use the cook's table to stand up its cards, then pick cooked beef or a baked potato", "color": "gray"}]
