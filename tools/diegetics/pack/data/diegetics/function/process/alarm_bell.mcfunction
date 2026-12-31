# exile_command:alarm_bell: use the bell bare-handed, or flip the lever, to ring it; guards muster and townsfolk shelter (only in a town)
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/alarm_bell {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/alarm_bell {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/alarm_bell {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/alarm_bell {toward:"west",away:"east",left:"north",right:"south",rot:-90}
commons found Demo Town
tellraw @s [{"text": "alarm_bell: ", "color": "aqua"}, {"text": "use the bell bare-handed, or flip the lever, to ring it; guards muster and townsfolk shelter (only in a town)", "color": "gray"}]
