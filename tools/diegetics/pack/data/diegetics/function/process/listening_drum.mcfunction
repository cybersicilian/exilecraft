# exile_core:listening_drum: watch the drum: when a sapper digs toward you, the drum shivers and points at the dig
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/build/listening_drum
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/build/listening_drum
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/build/listening_drum
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/build/listening_drum
tellraw @s [{"text": "listening_drum: ", "color": "aqua"}, {"text": "watch the drum: when a sapper digs toward you, the drum shivers and points at the dig", "color": "gray"}]
tellraw @s [{"text": "not set up: ", "color": "yellow"}, {"text": "no sapper digs behind the bank: wait for a raid, or a husk given RaiderRoles SAPPER (#2564)", "color": "gray"}]
