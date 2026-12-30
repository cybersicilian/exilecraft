# exile_core:crank_stamp_mill: load raw ore, turn the crank bare-handed (three turns an ore), take crushed ore from the front tray
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/crank_stamp_mill {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/crank_stamp_mill {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/crank_stamp_mill {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/crank_stamp_mill {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:raw_iron 8
tellraw @s [{"text": "crank_stamp_mill: ", "color": "aqua"}, {"text": "load raw ore, turn the crank bare-handed (three turns an ore), take crushed ore from the front tray", "color": "gray"}]
