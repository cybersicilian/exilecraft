# exile_core:quern: load wheat, turn the handle bare-handed as the ring touches the dial, take flour from the front tray
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/quern {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/quern {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/quern {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/quern {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:wheat 8
tellraw @s [{"text": "quern: ", "color": "aqua"}, {"text": "load wheat, turn the handle bare-handed as the ring touches the dial, take flour from the front tray", "color": "gray"}]
