# exile_frontier:choir_mirror: Use the mirror to turn it one way, then sneak and use it to turn it back.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/choir_mirror
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/choir_mirror
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/choir_mirror
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/choir_mirror
tellraw @s [{"text": "choir_mirror: ", "color": "aqua"}, {"text": "Use the mirror to turn it one way, then sneak and use it to turn it back.", "color": "gray"}]
