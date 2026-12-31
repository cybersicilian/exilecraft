# exile_core:process_pollution: dump garbage on either landfill and tailings on the lined one (right); use one bare-handed to see how full it is; use the scrubber behind them bare-handed to read this chunk's air
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_pollution
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_pollution
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_pollution
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_pollution
give @s exile_core:garbage 32
give @s exile_core:tailings 16
tellraw @s [{"text": "process_pollution: ", "color": "aqua"}, {"text": "dump garbage on either landfill and tailings on the lined one (right); use one bare-handed to see how full it is; use the scrubber behind them bare-handed to read this chunk's air", "color": "gray"}]
