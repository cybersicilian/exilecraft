# exile_core:process_celestech_structures: Place the loader on the power block with room for its 2×2 base. Select the tier 1 Stellar Fabricator. Insert the assembler and the parts, then start. Place the package in a clear 3×3×3 space.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_celestech_structures
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_celestech_structures
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_celestech_structures
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_celestech_structures
give @s celestech:structure_loader
give @s celestech:structure_assembler
give @s minecraft:copper_ingot 16
give @s celestech:containment_crystal 6
give @s minecraft:redstone 16
give @s minecraft:fire_charge 4
give @s alloyed:steel_ingot 24
give @s create:mechanical_piston 8
give @s alloyed:steel_sheet 5
give @s exile_core:installation_stellar_spindle 8
tellraw @s [{"text": "process_celestech_structures: ", "color": "aqua"}, {"text": "Place the loader on the power block with room for its 2\u00d72 base. Select the tier 1 Stellar Fabricator. Insert the assembler and the parts, then start. Place the package in a clear 3\u00d73\u00d73 space.", "color": "gray"}]
