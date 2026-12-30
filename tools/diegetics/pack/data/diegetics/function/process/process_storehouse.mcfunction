# exile_core:process_storehouse: use the controller (left of the doorway) bare-handed to check the walls; once it stands, its tags hang out
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_storehouse {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_storehouse {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_storehouse {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_storehouse {toward:"west",away:"east",left:"north",right:"south",rot:-90}
tellraw @s [{"text": "process_storehouse: ", "color": "aqua"}, {"text": "use the controller (left of the doorway) bare-handed to check the walls; once it stands, its tags hang out", "color": "gray"}]
