# exile_core:salt_pan: water into the pan, the fire boils it off (feed it), scrape the salt; only salt water gives a real yield
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/salt_pan
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/salt_pan
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/salt_pan
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/salt_pan
give @s minecraft:water_bucket
give @s minecraft:stick 8
tellraw @s [{"text": "salt_pan: ", "color": "aqua"}, {"text": "water into the pan, the fire boils it off (feed it), scrape the salt; only salt water gives a real yield", "color": "gray"}]
