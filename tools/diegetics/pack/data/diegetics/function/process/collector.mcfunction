# exile_core:collector: Check the collector empty-handed. Look in the chest after it makes a pile.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/collector
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/collector
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/collector
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/collector
tellraw @s [{"text": "collector: ", "color": "aqua"}, {"text": "Check the collector empty-handed. Look in the chest after it makes a pile.", "color": "gray"}]
