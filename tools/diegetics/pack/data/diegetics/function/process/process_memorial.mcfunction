# exile_core:process_memorial: use the chisel on the stone to pick an event (the town's founding is one), sneak-use to carve it, then read it bare-handed
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_memorial {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_memorial {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_memorial {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_memorial {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s exile_legends:carving_chisel
commons found Demo Town
exile demo_state memorial_event
tellraw @s [{"text": "process_memorial: ", "color": "aqua"}, {"text": "use the chisel on the stone to pick an event (the town's founding is one), sneak-use to carve it, then read it bare-handed", "color": "gray"}]
