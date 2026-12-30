# exile_core:process_box_trap: Put a carrot in the trap. When the rabbit enters, release it empty-handed.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_box_trap
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_box_trap
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_box_trap
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_box_trap
give @s minecraft:carrot 4
tellraw @s [{"text": "process_box_trap: ", "color": "aqua"}, {"text": "Put a carrot in the trap. When the rabbit enters, release it empty-handed.", "color": "gray"}]
