# exile_tinkers:trip_hammer_forge: strike the frame with the sledge hammer to form it, heat an ingot at the hearth, lay it on the anvil, pick the part, turn the crank behind within 5 blocks
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/trip_hammer_forge {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/trip_hammer_forge {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/trip_hammer_forge {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/trip_hammer_forge {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s tconstruct:sledge_hammer
give @s minecraft:iron_ingot 8
tellraw @s [{"text": "trip_hammer_forge: ", "color": "aqua"}, {"text": "strike the frame with the sledge hammer to form it, heat an ingot at the hearth, lay it on the anvil, pick the part, turn the crank behind within 5 blocks", "color": "gray"}]
