# exile_core:trail_market: Check the board for shortages. Copy prices with a Book and Quill and a blank sheet of parchment or paper.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/trail_market
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/trail_market
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/trail_market
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/trail_market
give @s minecraft:writable_book
give @s exile_core:parchment 2
give @s minecraft:paper 2
commons found Demo Town
tellraw @s [{"text": "trail_market: ", "color": "aqua"}, {"text": "Check the board for shortages. Copy prices with a Book and Quill and a blank sheet of parchment or paper.", "color": "gray"}]
