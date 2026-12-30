# exile_core:process_fish_pot: Bait the pot in the pool. Collect the catch empty-handed.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_fish_pot
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_fish_pot
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_fish_pot
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_fish_pot
give @s exile_core:cut_bait 4
tellraw @s [{"text": "process_fish_pot: ", "color": "aqua"}, {"text": "Bait the pot in the pool. Collect the catch empty-handed.", "color": "gray"}]
