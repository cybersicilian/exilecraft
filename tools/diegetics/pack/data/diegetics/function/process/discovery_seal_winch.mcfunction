# exile_frontier:discovery_seal_winch: Use the winch empty-handed while aiming at the dragon in the arena.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_seal_winch
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_seal_winch
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_seal_winch
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_seal_winch
tellraw @s [{"text": "discovery_seal_winch: ", "color": "aqua"}, {"text": "Use the winch empty-handed while aiming at the dragon in the arena.", "color": "gray"}]
