# exile_core:ammo_store: use arrows on the rack to stand them, then use it bare-handed to fill your worn ammo slots
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/ammo_store {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/ammo_store {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/ammo_store {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/ammo_store {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s tconstruct:arrow 32
tellraw @s [{"text": "ammo_store: ", "color": "aqua"}, {"text": "use arrows on the rack to stand them, then use it bare-handed to fill your worn ammo slots", "color": "gray"}]
