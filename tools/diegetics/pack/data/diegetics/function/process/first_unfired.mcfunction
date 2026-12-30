# exile_core:first_unfired: drop a bowl and pick it up; sneak-use bowls into the one-block pit, add grass then logs until the dial fills, light it
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_unfired
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_unfired
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_unfired
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_unfired
give @s exile_core:unfired_bowl 4
give @s minecraft:short_grass 4
give @s minecraft:oak_log 8
give @s tconstruct:flint_and_brick
tellraw @s [{"text": "first_unfired: ", "color": "aqua"}, {"text": "drop a bowl and pick it up; sneak-use bowls into the one-block pit, add grass then logs until the dial fills, light it", "color": "gray"}]
