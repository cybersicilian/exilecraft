# exile_core:sawhorse: lay a log across the sawhorse, use the saw on it five times
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/sawhorse {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/sawhorse {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/sawhorse {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/sawhorse {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:oak_log 2
give @s exile_tinkers:saw
tellraw @s [{"text": "sawhorse: ", "color": "aqua"}, {"text": "lay a log across the sawhorse, use the saw on it five times", "color": "gray"}]
