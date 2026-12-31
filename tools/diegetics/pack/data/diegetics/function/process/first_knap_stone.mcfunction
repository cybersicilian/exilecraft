# exile_core:first_knap_stone: drop the flint and pick it up; sneak-use it on the stone to lay it, sneak-use again to pick the head, strike the chips outside the outline with the granite
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_knap_stone
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_knap_stone
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_knap_stone
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_knap_stone
give @s minecraft:flint 2
give @s exile_tinkers:loose_granite 2
tellraw @s [{"text": "first_knap_stone: ", "color": "aqua"}, {"text": "drop the flint and pick it up; sneak-use it on the stone to lay it, sneak-use again to pick the head, strike the chips outside the outline with the granite", "color": "gray"}]
