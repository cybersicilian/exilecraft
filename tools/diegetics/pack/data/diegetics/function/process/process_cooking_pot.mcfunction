# exile_core:process_cooking_pot: use tomatoes on the pot one at a time (sauce), use it bare-handed to stir while it cooks, ladle it out with a bowl
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_cooking_pot
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_cooking_pot
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_cooking_pot
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_cooking_pot
give @s farmersdelight:tomato 8
give @s minecraft:bowl 4
tellraw @s [{"text": "process_cooking_pot: ", "color": "aqua"}, {"text": "use tomatoes on the pot one at a time (sauce), use it bare-handed to stir while it cooks, ladle it out with a bowl", "color": "gray"}]
