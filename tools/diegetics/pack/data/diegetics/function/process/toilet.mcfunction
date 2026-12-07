# exile_core:toilet: use the toilet bare-handed to go; sneak-use it bare-handed to scoop out the night soil
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/toilet {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/toilet {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/toilet {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/toilet {toward:"west",away:"east",left:"north",right:"south",rot:-90}
tellraw @s [{"text": "toilet: ", "color": "aqua"}, {"text": "use the toilet bare-handed to go; sneak-use it bare-handed to scoop out the night soil", "color": "gray"}]
tellraw @s [{"text": "not set up: ", "color": "yellow"}, {"text": "you can go only once your need has built up; no command fills it yet (#2564)", "color": "gray"}]
