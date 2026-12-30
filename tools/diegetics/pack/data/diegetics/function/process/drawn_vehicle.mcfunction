# exile_core:drawn_vehicle: use the wheelbarrow to take hold; sneak-use to open its hold and load it; push it to the chest and sneak-use to tip it out
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/drawn_vehicle {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/drawn_vehicle {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/drawn_vehicle {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/drawn_vehicle {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:cobblestone 32
tellraw @s [{"text": "drawn_vehicle: ", "color": "aqua"}, {"text": "use the wheelbarrow to take hold; sneak-use to open its hold and load it; push it to the chest and sneak-use to tip it out", "color": "gray"}]
