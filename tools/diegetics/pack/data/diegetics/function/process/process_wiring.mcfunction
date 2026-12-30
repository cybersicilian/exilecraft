# exile_core:process_wiring: Connect the motor to the demo supply with red wire. Add blue on the same tile. Wrench a strand to choose direction. Use the breaker to isolate it. In Survival, drive an Alternator.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_wiring
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_wiring
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_wiring
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_wiring
give @s exile_core:red_wire 8
give @s exile_core:blue_wire 4
give @s create:wrench
give @s exile_core:breaker
tellraw @s [{"text": "process_wiring: ", "color": "aqua"}, {"text": "Connect the motor to the demo supply with red wire. Add blue on the same tile. Wrench a strand to choose direction. Use the breaker to isolate it. In Survival, drive an Alternator.", "color": "gray"}]
