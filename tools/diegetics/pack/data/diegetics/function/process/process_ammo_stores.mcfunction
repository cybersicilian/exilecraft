# exile_core:process_ammo_stores: use shells and charges on the rack to shelve them, then bare-handed to take the stack you point at; arrows stand in the arrow rack on the left the same way
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_ammo_stores {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_ammo_stores {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_ammo_stores {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_ammo_stores {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s createbigcannons:solid_shot 2
give @s createbigcannons:powder_charge 4
give @s tconstruct:arrow 32
tellraw @s [{"text": "process_ammo_stores: ", "color": "aqua"}, {"text": "use shells and charges on the rack to shelve them, then bare-handed to take the stack you point at; arrows stand in the arrow rack on the left the same way", "color": "gray"}]
