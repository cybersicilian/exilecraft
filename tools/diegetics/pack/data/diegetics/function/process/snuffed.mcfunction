# exile_compat:snuffed: light the dead torch again with the flint and brick, bow drill or a fire charge
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/snuffed
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/snuffed
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/snuffed
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/snuffed
give @s tconstruct:flint_and_brick
give @s exile_core:bow_drill
give @s minecraft:fire_charge 4
tellraw @s [{"text": "snuffed: ", "color": "aqua"}, {"text": "light the dead torch again with the flint and brick, bow drill or a fire charge", "color": "gray"}]
