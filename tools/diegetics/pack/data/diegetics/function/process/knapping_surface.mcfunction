# exile_tinkers:knapping_surface: sneak-use flint on the stone to lay it, then strike the chips outside the outline with the granite
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/knapping_surface
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/knapping_surface
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/knapping_surface
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/knapping_surface
give @s minecraft:flint 16
give @s exile_tinkers:loose_granite 8
tellraw @s [{"text": "knapping_surface: ", "color": "aqua"}, {"text": "sneak-use flint on the stone to lay it, then strike the chips outside the outline with the granite", "color": "gray"}]
