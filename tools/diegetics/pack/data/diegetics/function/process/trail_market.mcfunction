# exile_core:trail_market: Check the board for shortages. Copy the prices with a Book and Quill and spare paper.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/trail_market
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/trail_market
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/trail_market
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/trail_market
give @s minecraft:writable_book
give @s minecraft:paper 4
commons found Demo Town
tellraw @s [{"text": "trail_market: ", "color": "aqua"}, {"text": "Check the board for shortages. Copy the prices with a Book and Quill and spare paper.", "color": "gray"}]
