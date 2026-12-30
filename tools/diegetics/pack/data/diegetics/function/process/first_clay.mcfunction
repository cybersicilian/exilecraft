# exile_core:first_clay: Dig the clay by hand. Crouch and use a ball on a solid top. Choose the bowl with an empty hand. Add clay and pinch it back to the outline.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_clay
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_clay
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_clay
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_clay
tellraw @s [{"text": "first_clay: ", "color": "aqua"}, {"text": "Dig the clay by hand. Crouch and use a ball on a solid top. Choose the bowl with an empty hand. Add clay and pinch it back to the outline.", "color": "gray"}]
