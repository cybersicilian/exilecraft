# exile_core:brew_shelf: shelve the draughts, then use it bare-handed to take one, and again at once for the rest (plain draughts; brew real ones with iron_cauldron if refused)
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/brew_shelf {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/brew_shelf {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/brew_shelf {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/brew_shelf {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s exile_core:draught 8
tellraw @s [{"text": "brew_shelf: ", "color": "aqua"}, {"text": "shelve the draughts, then use it bare-handed to take one, and again at once for the rest (plain draughts; brew real ones with iron_cauldron if refused)", "color": "gray"}]
