# exile_frontier:resonance_panel: press the panel to step the danger through Standard, Dissonant and Hollow and back; after a boss falls it won't go lower
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/resonance_panel {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/resonance_panel {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/resonance_panel {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/resonance_panel {toward:"west",away:"east",left:"north",right:"south",rot:-90}
tellraw @s [{"text": "resonance_panel: ", "color": "aqua"}, {"text": "press the panel to step the danger through Standard, Dissonant and Hollow and back; after a boss falls it won't go lower", "color": "gray"}]
