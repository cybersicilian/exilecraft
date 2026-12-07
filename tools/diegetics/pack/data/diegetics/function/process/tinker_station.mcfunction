# exile_core:tinker_station: sneak-use the head on the top, add handle and binding, strike with the granite until it locks
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/tinker_station {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/tinker_station {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/tinker_station {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/tinker_station {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s tconstruct:pick_head[tconstruct:material="tconstruct:flint"]
give @s tconstruct:tool_handle[tconstruct:material="tconstruct:wood"]
give @s tconstruct:tool_binding[tconstruct:material="tconstruct:flint"]
give @s exile_tinkers:loose_granite
tellraw @s [{"text": "tinker_station: ", "color": "aqua"}, {"text": "sneak-use the head on the top, add handle and binding, strike with the granite until it locks", "color": "gray"}]
