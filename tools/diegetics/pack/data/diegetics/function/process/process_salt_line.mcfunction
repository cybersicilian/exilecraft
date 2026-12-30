# exile_core:process_salt_line: use rock salt on the ground to sprinkle a line and close it round a spot; undead won't cross it
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_salt_line
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_salt_line
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_salt_line
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_salt_line
give @s exile_core:rock_salt 32
tellraw @s [{"text": "process_salt_line: ", "color": "aqua"}, {"text": "use rock salt on the ground to sprinkle a line and close it round a spot; undead won't cross it", "color": "gray"}]
