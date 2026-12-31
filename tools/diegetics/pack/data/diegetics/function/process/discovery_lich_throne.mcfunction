# exile_frontier:discovery_lich_throne: Use the signet on the throne in the keep to call the Dread Lich.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_lich_throne
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_lich_throne
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_lich_throne
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_lich_throne
give @s exile_frontier:castellans_signet
tellraw @s [{"text": "discovery_lich_throne: ", "color": "aqua"}, {"text": "Use the signet on the throne in the keep to call the Dread Lich.", "color": "gray"}]
