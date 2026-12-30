# exile_core:process_specimen_case: Catch an insect with the net and place it in the case. Add another from the same family.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_specimen_case
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_specimen_case
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_specimen_case
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_specimen_case
give @s butterflies:butterfly_net
tellraw @s [{"text": "process_specimen_case: ", "color": "aqua"}, {"text": "Catch an insect with the net and place it in the case. Add another from the same family.", "color": "gray"}]
