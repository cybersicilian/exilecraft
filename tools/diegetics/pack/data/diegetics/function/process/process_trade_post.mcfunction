# exile_core:process_trade_post: use goods on it to set them for sale; use the dish to take what they fetched
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_trade_post
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_trade_post
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_trade_post
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_trade_post
give @s minecraft:wheat 32
give @s minecraft:bread 16
tellraw @s [{"text": "process_trade_post: ", "color": "aqua"}, {"text": "use goods on it to set them for sale; use the dish to take what they fetched", "color": "gray"}]
