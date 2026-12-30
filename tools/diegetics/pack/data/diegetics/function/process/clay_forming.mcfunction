# exile_core:clay_forming: Crouch and use clay on the stone to begin. Cycle to a bowl with an empty hand. Add clay with Use and pinch by hitting a column. Fire the finished blank in a pit kiln.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/clay_forming
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/clay_forming
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/clay_forming
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/clay_forming
give @s minecraft:clay_ball 16
tellraw @s [{"text": "clay_forming: ", "color": "aqua"}, {"text": "Crouch and use clay on the stone to begin. Cycle to a bowl with an empty hand. Add clay with Use and pinch by hitting a column. Fire the finished blank in a pit kiln.", "color": "gray"}]
