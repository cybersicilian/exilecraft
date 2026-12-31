# exile_compat:blueprint_workbench: Open the workbench after unlocking The Warden chapter. Draw with planks from the hotbar and save the blueprint to the journal.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/blueprint_workbench
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/blueprint_workbench
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/blueprint_workbench
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/blueprint_workbench
give @s minecraft:oak_planks 8
tellraw @s [{"text": "blueprint_workbench: ", "color": "aqua"}, {"text": "Open the workbench after unlocking The Warden chapter. Draw with planks from the hotbar and save the blueprint to the journal.", "color": "gray"}]
