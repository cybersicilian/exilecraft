# exile_core:first_stockpile: use cordage on each of the four posts in turn around the loop, then once more on the first to close it
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_stockpile
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_stockpile
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_stockpile
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_stockpile
give @s exile_tinkers:cordage 8
give @s minecraft:cobblestone 32
tellraw @s [{"text": "first_stockpile: ", "color": "aqua"}, {"text": "use cordage on each of the four posts in turn around the loop, then once more on the first to close it", "color": "gray"}]
