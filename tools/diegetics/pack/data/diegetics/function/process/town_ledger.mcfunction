# exile_core:town_ledger: use the book to read the ledger, beads on the desk to pay in, the drawer bare-handed to draw your account
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/town_ledger {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/town_ledger {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/town_ledger {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/town_ledger {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s exile_commons:garnet_bead 8
commons found Demo Town
tellraw @s [{"text": "town_ledger: ", "color": "aqua"}, {"text": "use the book to read the ledger, beads on the desk to pay in, the drawer bare-handed to draw your account", "color": "gray"}]
