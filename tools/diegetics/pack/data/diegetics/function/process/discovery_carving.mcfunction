# exile_legends:discovery_carving: Craft the chisel with iron above a stick. Use it on the stone to browse events, then sneak and use it to carve one.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_carving {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_carving {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_carving {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_carving {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:iron_ingot
give @s minecraft:stick
commons found Demo Town
exile demo_state memorial_event
tellraw @s [{"text": "discovery_carving: ", "color": "aqua"}, {"text": "Craft the chisel with iron above a stick. Use it on the stone to browse events, then sneak and use it to carve one.", "color": "gray"}]
