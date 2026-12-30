# exile_core:vise: Clamp the finished sword. Lay a Sigil of Socketing on it. Strike with granite, fit the supplied gem and strike again. Use an empty hand to unclamp.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/vise {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/vise {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/vise {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/vise {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s exile_tinkers:gun_barrel[custom_data={Material:"tconstruct:iron"}]
give @s exile_tinkers:gun_lock[custom_data={Material:"tconstruct:iron"}]
give @s exile_tinkers:gun_stock[custom_data={Material:"tconstruct:wood"}]
give @s apotheosis:sigil_of_socketing 2
give @s exile_tinkers:loose_granite
give @s tconstruct:repair_kit[custom_data={Material:"tconstruct:wood"}]
give @s minecraft:redstone 45
give @s minecraft:writable_book
exile demo_state socket_stock
tellraw @s [{"text": "vise: ", "color": "aqua"}, {"text": "Clamp the finished sword. Lay a Sigil of Socketing on it. Strike with granite, fit the supplied gem and strike again. Use an empty hand to unclamp.", "color": "gray"}]
