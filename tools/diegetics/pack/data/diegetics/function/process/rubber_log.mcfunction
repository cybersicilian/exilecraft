# exile_wilderness:rubber_log: use a bowl on the log where the cut weeps white latex; it weeps again after a while
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/rubber_log
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/rubber_log
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/rubber_log
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/rubber_log
give @s minecraft:bowl 4
tellraw @s [{"text": "rubber_log: ", "color": "aqua"}, {"text": "use a bowl on the log where the cut weeps white latex; it weeps again after a while", "color": "gray"}]
