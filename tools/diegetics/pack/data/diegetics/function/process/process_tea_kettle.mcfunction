# exile_core:process_tea_kettle: Fill the kettle from the bucket. Add Dried Green Tea and a glass bottle. Add Blaze Powder twice for heat. Wait, then take Green Tea with an empty hand.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_tea_kettle
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_tea_kettle
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_tea_kettle
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_tea_kettle
give @s minecraft:water_bucket
give @s herbalbrews:dried_green_tea 2
give @s minecraft:glass_bottle 2
give @s minecraft:blaze_powder 2
tellraw @s [{"text": "process_tea_kettle: ", "color": "aqua"}, {"text": "Fill the kettle from the bucket. Add Dried Green Tea and a glass bottle. Add Blaze Powder twice for heat. Wait, then take Green Tea with an empty hand.", "color": "gray"}]
