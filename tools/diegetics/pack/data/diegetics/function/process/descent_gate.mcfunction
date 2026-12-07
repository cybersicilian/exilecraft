# exile_frontier:descent_gate: use the gate to see its refusal
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/descent_gate
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/descent_gate
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/descent_gate
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/descent_gate
tellraw @s [{"text": "descent_gate: ", "color": "aqua"}, {"text": "use the gate to see its refusal", "color": "gray"}]
tellraw @s [{"text": "not set up: ", "color": "yellow"}, {"text": "a real descent needs a Foundry's Descent chamber after the Foundry Keeper falls (#2564)", "color": "gray"}]
