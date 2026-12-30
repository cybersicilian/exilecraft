# exile_wilderness:mistreed: Run above the Welkin cloud sea. Wait for droplets and use a glass bottle on the reed.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/mistreed
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/mistreed
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/mistreed
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/mistreed
give @s minecraft:glass_bottle 2
tellraw @s [{"text": "mistreed: ", "color": "aqua"}, {"text": "Run above the Welkin cloud sea. Wait for droplets and use a glass bottle on the reed.", "color": "gray"}]
