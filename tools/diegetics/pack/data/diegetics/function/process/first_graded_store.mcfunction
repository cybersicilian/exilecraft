# exile_core:first_graded_store: Craft an oak chest with seven planks around an empty centre and copper at the top middle. Check its grade.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_graded_store
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_graded_store
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_graded_store
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_graded_store
give @s minecraft:oak_planks 7
give @s minecraft:copper_ingot
tellraw @s [{"text": "first_graded_store: ", "color": "aqua"}, {"text": "Craft an oak chest with seven planks around an empty centre and copper at the top middle. Check its grade.", "color": "gray"}]
