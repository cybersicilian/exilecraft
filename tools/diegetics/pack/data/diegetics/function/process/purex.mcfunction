# exile_core:purex: Check the machine with an empty hand. It accepts cooled rods with at least 75% burnup.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/purex
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/purex
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/purex
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/purex
give @s hbm:rbmk_fuel_meu
tellraw @s [{"text": "purex: ", "color": "aqua"}, {"text": "Check the machine with an empty hand. It accepts cooled rods with at least 75% burnup.", "color": "gray"}]
