# exile_frontier:noon_reader: In the Long Noon, leave the Ritual Cairn open to the sky. Crouch and use the Starlit Lens or shard with your other hand empty. Stand and use it in open air.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/noon_reader
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/noon_reader
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/noon_reader
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/noon_reader
give @s exile_frontier:starlit_lens
give @s minecraft:amethyst_shard
tellraw @s [{"text": "noon_reader: ", "color": "aqua"}, {"text": "In the Long Noon, leave the Ritual Cairn open to the sky. Crouch and use the Starlit Lens or shard with your other hand empty. Stand and use it in open air.", "color": "gray"}]
