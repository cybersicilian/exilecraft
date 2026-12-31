# exile_frontier:discovery_casting_stone: Use the lure on the casting stone in the Crucible Wyrm arena.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_casting_stone
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_casting_stone
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_casting_stone
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_casting_stone
give @s exile_frontier:starfire_lure
tellraw @s [{"text": "discovery_casting_stone: ", "color": "aqua"}, {"text": "Use the lure on the casting stone in the Crucible Wyrm arena.", "color": "gray"}]
