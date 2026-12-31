# exile_frontier:discovery_feed_chute: Send the cask down the chute in the Sapper Leviathan arena.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_feed_chute
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_feed_chute
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_feed_chute
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_feed_chute
give @s exile_frontier:gorging_cask
tellraw @s [{"text": "discovery_feed_chute: ", "color": "aqua"}, {"text": "Send the cask down the chute in the Sapper Leviathan arena.", "color": "gray"}]
