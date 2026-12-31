# exile_core:listening_drum: watch the drum: a sapper digs toward you through the bank, and the drum shivers and points at the dig
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/listening_drum
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/listening_drum
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/listening_drum
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/listening_drum
exile demo_state sapper
tellraw @s [{"text": "listening_drum: ", "color": "aqua"}, {"text": "watch the drum: a sapper digs toward you through the bank, and the drum shivers and points at the dig", "color": "gray"}]
