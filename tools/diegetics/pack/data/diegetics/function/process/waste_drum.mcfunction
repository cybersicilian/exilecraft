# exile_core:waste_drum: Put one piece of waste in the drum. Keep the water below it in place.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/waste_drum
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/waste_drum
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/waste_drum
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/waste_drum
give @s hbm:nuclear_waste
tellraw @s [{"text": "waste_drum: ", "color": "aqua"}, {"text": "Put one piece of waste in the drum. Keep the water below it in place.", "color": "gray"}]
