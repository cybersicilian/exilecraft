# exile_core:tinker_station: Use the head on the anvil top or side. Aim at the same anvil to add the handle and binding, then use the granite until the tool locks.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/tinker_station
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/tinker_station
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/tinker_station
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/tinker_station
give @s tconstruct:pick_head[custom_data={Material:"tconstruct:flint"}]
give @s tconstruct:tool_handle[custom_data={Material:"tconstruct:wood"}]
give @s tconstruct:tool_binding[custom_data={Material:"tconstruct:flint"}]
give @s exile_tinkers:loose_granite
tellraw @s [{"text": "tinker_station: ", "color": "aqua"}, {"text": "Use the head on the anvil top or side. Aim at the same anvil to add the handle and binding, then use the granite until the tool locks.", "color": "gray"}]
