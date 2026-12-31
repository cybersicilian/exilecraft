# exile_core:process_stove: use coal on the stove, light it with a fire charge, then dough and a water bottle one by one (farmer's bread), wait, take it bare-handed; no screen opens
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_stove
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_stove
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_stove
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_stove
give @s minecraft:coal 4
give @s minecraft:fire_charge 2
give @s create:dough 2
give @s minecraft:potion[potion_contents={potion:"minecraft:water"}] 2
tellraw @s [{"text": "process_stove: ", "color": "aqua"}, {"text": "use coal on the stove, light it with a fire charge, then dough and a water bottle one by one (farmer's bread), wait, take it bare-handed; no screen opens", "color": "gray"}]
