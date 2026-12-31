# exile_core:first_work_crate: place a crate against the workbench's side, use its arrow board to set in or out, use planks on the lid's board to set a sample
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_work_crate
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_work_crate
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_work_crate
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_work_crate
give @s exile_core:work_crate 2
give @s minecraft:oak_planks 16
tellraw @s [{"text": "first_work_crate: ", "color": "aqua"}, {"text": "place a crate against the workbench's side, use its arrow board to set in or out, use planks on the lid's board to set a sample", "color": "gray"}]
