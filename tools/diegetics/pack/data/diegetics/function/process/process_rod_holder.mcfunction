# exile_core:process_rod_holder: with bait in your bag, set the rod in the holder (it faces the pool), skip past dawn, take the catch bare-handed
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/process_rod_holder {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/process_rod_holder {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/process_rod_holder {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/process_rod_holder {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s tconstruct:fishing_rod
give @s tide:bait 4
tellraw @s [{"text": "process_rod_holder: ", "color": "aqua"}, {"text": "with bait in your bag, set the rod in the holder (it faces the pool), skip past dawn, take the catch bare-handed", "color": "gray"}]
tellraw @s [{"text": "not set up: ", "color": "yellow"}, {"text": "the night's roll needs the fishing.night_lines perk, which no command grants yet (#2564)", "color": "gray"}]
