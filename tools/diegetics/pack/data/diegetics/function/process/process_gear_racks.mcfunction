# exile_core:process_gear_racks: point at a place on a rack and use the weapon or armour to hang it; bare-handed takes it back
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_gear_racks {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_gear_racks {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_gear_racks {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_gear_racks {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s tconstruct:kama
give @s tconstruct:sword
give @s tconstruct:travelers_helmet
give @s tconstruct:travelers_chestplate
tellraw @s [{"text": "process_gear_racks: ", "color": "aqua"}, {"text": "point at a place on a rack and use the weapon or armour to hang it; bare-handed takes it back", "color": "gray"}]
