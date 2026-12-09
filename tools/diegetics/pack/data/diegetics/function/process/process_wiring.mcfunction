# exile_core:process_wiring: place a red wire between source and motor, add a blue strand on that tile, wrench a strand to set in, out, both or off; set a breaker in the line and use it to open and close it
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/process_wiring
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/process_wiring
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/process_wiring
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/process_wiring
give @s exile_core:red_wire 8
give @s exile_core:blue_wire 4
give @s create:wrench
give @s exile_core:breaker
tellraw @s [{"text": "process_wiring: ", "color": "aqua"}, {"text": "place a red wire between source and motor, add a blue strand on that tile, wrench a strand to set in, out, both or off; set a breaker in the line and use it to open and close it", "color": "gray"}]
