# exile_core:silex: Use the sealed bucket on the inlet and check the tank before connecting a laser.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/silex
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/silex
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/silex
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/silex
give @s hbm:uranium_hexafluoride_bucket
tellraw @s [{"text": "silex: ", "color": "aqua"}, {"text": "Use the sealed bucket on the inlet and check the tank before connecting a laser.", "color": "gray"}]
