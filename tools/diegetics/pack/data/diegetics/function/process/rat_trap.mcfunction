# exile_legends:rat_trap: watch the rat in the pen step on the trap, then use the sprung trap bare-handed to set it again
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/rat_trap
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/rat_trap
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/rat_trap
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/rat_trap
give @s exile_legends:rat_trap 2
tellraw @s [{"text": "rat_trap: ", "color": "aqua"}, {"text": "watch the rat in the pen step on the trap, then use the sprung trap bare-handed to set it again", "color": "gray"}]
