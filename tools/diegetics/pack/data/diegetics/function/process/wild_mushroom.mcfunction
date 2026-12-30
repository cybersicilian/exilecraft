# exile_wilderness:wild_mushroom: use a patch with caps up to pick 1 to 2; the threads fruit again after rain in season
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/wild_mushroom
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/wild_mushroom
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/wild_mushroom
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/wild_mushroom
tellraw @s [{"text": "wild_mushroom: ", "color": "aqua"}, {"text": "use a patch with caps up to pick 1 to 2; the threads fruit again after rain in season", "color": "gray"}]
