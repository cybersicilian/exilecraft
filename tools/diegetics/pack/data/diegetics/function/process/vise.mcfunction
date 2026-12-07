# exile_core:vise: clamp the work in the vise, lay the sigil of socketing on it, strike with the granite to seat it; bare hand unclamps
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/build/vise {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/build/vise {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/build/vise {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/build/vise {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s exile_tinkers:gun_barrel[custom_data={Material:"tconstruct:iron"}]
give @s exile_tinkers:gun_lock[custom_data={Material:"tconstruct:iron"}]
give @s exile_tinkers:gun_stock[custom_data={Material:"tconstruct:wood"}]
give @s apotheosis:sigil_of_socketing 2
give @s exile_tinkers:loose_granite
tellraw @s [{"text": "vise: ", "color": "aqua"}, {"text": "clamp the work in the vise, lay the sigil of socketing on it, strike with the granite to seat it; bare hand unclamps", "color": "gray"}]
