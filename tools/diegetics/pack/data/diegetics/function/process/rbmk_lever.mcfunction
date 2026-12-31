# exile_core:rbmk_lever: Use the upper half of the lever, then the lower half. Check the manual control column after each step.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/rbmk_lever
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/rbmk_lever
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/rbmk_lever
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/rbmk_lever
tellraw @s [{"text": "rbmk_lever: ", "color": "aqua"}, {"text": "Use the upper half of the lever, then the lower half. Check the manual control column after each step.", "color": "gray"}]
