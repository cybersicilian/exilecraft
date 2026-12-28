# exile_core:process_celestech_structures: Choose a blueprint in the loader. Insert the assembler and add the listed materials from the creative inventory.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/process_celestech_structures
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/process_celestech_structures
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/process_celestech_structures
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/process_celestech_structures
give @s celestech:structure_assembler
tellraw @s [{"text": "process_celestech_structures: ", "color": "aqua"}, {"text": "Choose a blueprint in the loader. Insert the assembler and add the listed materials from the creative inventory.", "color": "gray"}]
