# exile_core:first_clay_cauldron: place the clay cauldron on the lit campfire, fill it with water, add wheat then apple, stir with the paddle, pump the bellows three times
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_clay_cauldron
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_clay_cauldron
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_clay_cauldron
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_clay_cauldron
give @s exile_core:clay_cauldron
give @s minecraft:water_bucket
give @s minecraft:wheat 4
give @s minecraft:apple 4
give @s exile_core:paddle
give @s exile_core:bellows
tellraw @s [{"text": "first_clay_cauldron: ", "color": "aqua"}, {"text": "place the clay cauldron on the lit campfire, fill it with water, add wheat then apple, stir with the paddle, pump the bellows three times", "color": "gray"}]
