# exile_core:first_raw_hide: drop a hide and pick it up; lay it with two bark strips on the stump and craft, hang the result on the rack; hang the other bare to dry to rawhide
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_raw_hide {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_raw_hide {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_raw_hide {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_raw_hide {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s exile_core:raw_hide 2
give @s exile_tinkers:bark_strip 4
tellraw @s [{"text": "first_raw_hide: ", "color": "aqua"}, {"text": "drop a hide and pick it up; lay it with two bark strips on the stump and craft, hang the result on the rack; hang the other bare to dry to rawhide", "color": "gray"}]
