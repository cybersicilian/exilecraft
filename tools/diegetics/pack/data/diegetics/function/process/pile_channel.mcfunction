# exile_core:pile_channel: Fit the control rod in the channel and check its position.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/pile_channel
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/pile_channel
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/pile_channel
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/pile_channel
give @s hbm:pile_control_rod
tellraw @s [{"text": "pile_channel: ", "color": "aqua"}, {"text": "Fit the control rod in the channel and check its position.", "color": "gray"}]
