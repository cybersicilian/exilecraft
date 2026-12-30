# exile_core:greenhouse: strike the house with the sledge hammer to form it, then charcoal on the stove by the doorway; the wheat grows out of season
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/greenhouse {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/greenhouse {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/greenhouse {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/greenhouse {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s tconstruct:sledge_hammer
give @s minecraft:charcoal 16
give @s minecraft:wheat_seeds 16
tellraw @s [{"text": "greenhouse: ", "color": "aqua"}, {"text": "strike the house with the sledge hammer to form it, then charcoal on the stove by the doorway; the wheat grows out of season", "color": "gray"}]
