# exile_core:process_charcoal_pit: light the top of the exposed log (not sneaking): the earth-sealed pile becomes a charcoal pit; use it bare-handed for progress
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_charcoal_pit
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_charcoal_pit
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_charcoal_pit
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_charcoal_pit
give @s tconstruct:flint_and_brick
tellraw @s [{"text": "process_charcoal_pit: ", "color": "aqua"}, {"text": "light the top of the exposed log (not sneaking): the earth-sealed pile becomes a charcoal pit; use it bare-handed for progress", "color": "gray"}]
