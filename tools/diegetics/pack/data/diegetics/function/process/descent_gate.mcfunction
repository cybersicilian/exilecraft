# exile_frontier:descent_gate: the Keeper has fallen (for good, in this world): use the gate and the floor breaks open into a drop to the landing below (a plain trip down without a portal mod)
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/descent_gate
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/descent_gate
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/descent_gate
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/descent_gate
exile demo_state keeper_fallen
tellraw @s [{"text": "descent_gate: ", "color": "aqua"}, {"text": "the Keeper has fallen (for good, in this world): use the gate and the floor breaks open into a drop to the landing below (a plain trip down without a portal mod)", "color": "gray"}]
