# exile_core:emporium_counter: Use a tray empty-handed to hear the price. Put beads on the counter and use the tray again to buy.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/emporium_counter {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/emporium_counter {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/emporium_counter {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/emporium_counter {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:beef 32
give @s exile_commons:garnet_bead 16
commons found Demo Town
exile demo_state stall_keeper
tellraw @s [{"text": "emporium_counter: ", "color": "aqua"}, {"text": "Use a tray empty-handed to hear the price. Put beads on the counter and use the tray again to buy.", "color": "gray"}]
